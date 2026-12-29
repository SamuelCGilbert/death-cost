/*
 * Copyright (c) 2026, SamuelCGilbert
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.deathcost.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class DeathCostEngineTest
{
	// prices are made up; IDs are real so ItemRules apply
	private static final DeathItem TBOW = item(20997, "Twisted bow", 1_400_000_000L, true);
	private static final DeathItem SCYTHE = item(22325, "Scythe of vitur", 900_000_000L, true);
	private static final DeathItem TORVA = item(26382, "Torva full helm", 250_000_000L, true);
	private static final DeathItem BOWFA = item(25865, "Bow of faerdhinen", 30_000_000L, true);
	private static final DeathItem ANGUISH = item(19547, "Necklace of anguish", 15_000_000L, true);
	private static final DeathItem BLOWPIPE = item(12926, "Toxic blowpipe", 5_000_000L, true);
	private static final DeathItem DHIDE = item(2503, "Black d'hide body", 8_000L, true);
	private static final DeathItem RUNE_POUCH = item(12791, "Rune pouch", 0, false);
	private static final DeathItem LOOTING_BAG = item(11941, "Looting bag", 0, false);
	private static final DeathItem BOND = item(13190, "Old school bond", 9_000_000L, true);
	private static final DeathItem FIRE_CAPE = item(6570, "Fire cape", 0, false);
	private static final DeathItem INFERNAL = item(21295, "Infernal cape", 0, false);
	private static final DeathItem INFERNAL_L = item(24224, "Infernal cape (l)", 0, false);
	private static final DeathItem AVERNIC = item(22322, "Avernic defender", 0, false);
	private static final DeathItem BARROWS_GLOVES = item(7462, "Barrows gloves", 0, false);
	private static final DeathItem GRACEFUL = item(11850, "Graceful hood", 0, false);

	private static DeathItem item(int id, String name, long price, boolean tradeable)
	{
		return new DeathItem(id, name, 1, price, tradeable);
	}

	private static DeathItem stack(int id, String name, int qty, long price)
	{
		return new DeathItem(id, name, qty, price, true);
	}

	private static DeathScenario.DeathScenarioBuilder at(Location l)
	{
		return DeathScenario.builder().location(l);
	}

	private static DeathEstimate est(DeathScenario.DeathScenarioBuilder b, DeathItem... items)
	{
		return DeathCostEngine.estimate(Arrays.asList(items), b.build());
	}

	private static int qty(DeathEstimate e, String name, Fate fate)
	{
		int q = 0;
		for (ItemOutcome o : e.getItems())
		{
			if (o.getName().equals(name) && o.getFate() == fate)
			{
				q += o.getQuantity();
			}
		}
		return q;
	}

	// --- fee formulas ---

	@Test
	public void graveTiers()
	{
		assertEquals(0, Fees.graveTier(99_999));
		assertEquals(1_000, Fees.graveTier(100_000));
		assertEquals(1_000, Fees.graveTier(999_999));
		assertEquals(10_000, Fees.graveTier(1_000_000));
		assertEquals(10_000, Fees.graveTier(9_999_999));
		assertEquals(100_000, Fees.graveTier(10_000_000));
	}

	@Test
	public void graveFeeCapsAt500k()
	{
		List<ItemOutcome> six = Arrays.asList(
			o(20_000_000), o(20_000_000), o(20_000_000), o(20_000_000), o(20_000_000), o(20_000_000));
		assertEquals(500_000, Fees.grave(six, false));
		assertEquals(250_000, Fees.grave(six, true));
	}

	@Test
	public void deathsOfficeIsFivePercentOfItemsOver100k()
	{
		List<ItemOutcome> list = Arrays.asList(o(99_999), o(100_000), o(30_000_000));
		assertEquals(5_000 + 1_500_000, Fees.deathsOffice(list, false));
		assertEquals(2_500 + 750_000, Fees.deathsOffice(list, true));
	}

	private static ItemOutcome o(long value)
	{
		return new ItemOutcome(1, "x", 1, Fate.GRAVE, value, 0, true);
	}

	// --- kept items ---

	@Test
	public void keepsThreeMostValuableUnskulled()
	{
		DeathEstimate e = est(at(Location.DEFAULT), DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE);
		assertEquals(1, qty(e, "Twisted bow", Fate.KEPT));
		assertEquals(1, qty(e, "Bow of faerdhinen", Fate.KEPT));
		assertEquals(1, qty(e, "Necklace of anguish", Fate.KEPT));
		assertEquals(1, qty(e, "Toxic blowpipe", Fate.GRAVE));
		assertEquals(1, qty(e, "Black d'hide body", Fate.GRAVE));
		// blowpipe 5m -> 10k, d'hide free
		assertEquals(10_000, e.getTotalCost());
		assertEquals(3, e.getKeptSlots());
	}

	@Test
	public void protectItemAddsOneAndSkullRemovesThree()
	{
		assertEquals(4, DeathCostEngine.keptSlots(DeathScenario.builder().protectItem(true).build()));
		assertEquals(0, DeathCostEngine.keptSlots(DeathScenario.builder().skulled(true).build()));
		assertEquals(1, DeathCostEngine.keptSlots(DeathScenario.builder().skulled(true).protectItem(true).build()));
		// no Protect Item on high-risk worlds
		assertEquals(3, DeathCostEngine.keptSlots(DeathScenario.builder().protectItem(true).highRisk(true).build()));
		// UIM keep nothing
		assertEquals(0, DeathCostEngine.keptSlots(DeathScenario.builder().protectItem(true)
			.accountType(AccountType.ULTIMATE_IRONMAN).build()));
	}

	@Test
	public void keptSlotsCountUnitsOfAStack()
	{
		DeathItem darts = stack(11230, "Dragon dart", 1000, 9_000);
		DeathEstimate e = est(at(Location.DEFAULT), darts, DHIDE);
		assertEquals(3, qty(e, "Dragon dart", Fate.KEPT));
		assertEquals(997, qty(e, "Dragon dart", Fate.GRAVE));
		// 997 x 9k = 8.97m stack -> 10k tier, marked as estimate
		assertEquals(10_000, e.getTotalCost());
		assertTrue(e.isEstimate());
	}

	@Test
	public void bondIsAlwaysKeptWithoutUsingASlot()
	{
		DeathEstimate e = est(at(Location.DEFAULT).skulled(true), BOND, BLOWPIPE);
		assertEquals(1, qty(e, "Old school bond", Fate.ALWAYS_KEPT));
		assertEquals(1, qty(e, "Toxic blowpipe", Fate.GRAVE));
	}

	@Test
	public void lootingBagIsAlwaysLostButRunePouchOnlyInPvp()
	{
		DeathEstimate pvm = est(at(Location.DEFAULT), LOOTING_BAG, RUNE_POUCH);
		assertEquals(1, qty(pvm, "Looting bag", Fate.DELETED));
		assertEquals(0, qty(pvm, "Rune pouch", Fate.DELETED));

		DeathEstimate pvp = est(at(Location.DEFAULT).wildernessLevel(10).killedByPlayer(true), LOOTING_BAG, RUNE_POUCH);
		assertEquals(1, qty(pvp, "Rune pouch", Fate.DELETED));
	}

	// --- grave and Death's Office ---

	@Test
	public void graveVersusDeathsOffice()
	{
		DeathEstimate e = est(at(Location.DEFAULT).skulled(true), TBOW, SCYTHE, BLOWPIPE);
		// 100k + 100k + 10k
		assertEquals(210_000, e.getTotalCost());
		assertEquals(Fees.FREE_BELOW, 100_000);
		assertEquals(70_000_000 + 45_000_000 + 250_000, e.getAlternatives().get(0).getCoins());
	}

	@Test
	public void ironmanHalvesGraveFees()
	{
		DeathEstimate e = est(at(Location.DEFAULT).skulled(true).accountType(AccountType.HARDCORE_IRONMAN), TBOW, BLOWPIPE);
		assertEquals(55_000, e.getTotalCost());
	}

	@Test
	public void uimDropsEverythingForFree()
	{
		DeathEstimate e = est(at(Location.DEFAULT).protectItem(true).accountType(AccountType.ULTIMATE_IRONMAN), TBOW, BLOWPIPE);
		assertEquals(0, e.getTotalCost());
		assertEquals(1, qty(e, "Twisted bow", Fate.GROUND));
		assertEquals(0, e.getKeptSlots());
	}

	@Test
	public void lockedItemsAreKeptInPvm()
	{
		DeathEstimate e = est(at(Location.VORKATH).skulled(true), INFERNAL_L);
		assertEquals(1, qty(e, "Infernal cape (l)", Fate.ALWAYS_KEPT));
		// nothing to retrieve, so no fee
		assertEquals(0, e.getTotalCost());
	}

	// --- learner discounts ---

	@Test
	public void dt2DiscountAppliesBelowFiveKills()
	{
		DeathEstimate learner = est(at(Location.VARDORVIS).skulled(true).killCount(2), TBOW, SCYTHE);
		assertEquals(50_000, learner.getTotalCost());
		DeathEstimate veteran = est(at(Location.VARDORVIS).skulled(true).killCount(5), TBOW, SCYTHE);
		assertEquals(200_000, veteran.getTotalCost());
		DeathEstimate unknown = est(at(Location.VARDORVIS).skulled(true), TBOW, SCYTHE);
		assertEquals(200_000, unknown.getTotalCost());
		assertTrue(unknown.getNotes().stream().anyMatch(n -> n.contains("isn't known")));
	}

	@Test
	public void colosseumDiscountCapsAt125k()
	{
		DeathItem[] many = new DeathItem[8];
		for (int i = 0; i < many.length; i++)
		{
			many[i] = item(1000 + i, "Item " + i, 20_000_000L, true);
		}
		DeathEstimate e = est(at(Location.FORTIS_COLOSSEUM).skulled(true).killCount(40), many);
		assertEquals(125_000, e.getTotalCost());
	}

	// --- Item Retrieval Services ---

	@Test
	public void retrievalFeeIsFlat()
	{
		assertEquals(100_000, est(at(Location.VORKATH), DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE).getTotalCost());
		assertEquals(50_000, est(at(Location.GROTESQUE_GUARDIANS), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(25_000, est(at(Location.HESPORI), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(60_000, est(at(Location.NIGHTMARE), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
	}

	@Test
	public void retrievalIsFreeWhenEverythingIsKept()
	{
		assertEquals(0, est(at(Location.VORKATH), TBOW, BOWFA, ANGUISH).getTotalCost());
	}

	@Test
	public void zulrahRules()
	{
		assertEquals(0, est(at(Location.ZULRAH).killCount(49), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(100_000, est(at(Location.ZULRAH).killCount(50), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(100_000, est(at(Location.ZULRAH), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(0, est(at(Location.ZULRAH).killCount(500).accountType(AccountType.ULTIMATE_IRONMAN),
			DHIDE, BOWFA).getTotalCost());
	}

	@Test
	public void theatreEntryModeIsFree()
	{
		assertEquals(100_000, est(at(Location.THEATRE_OF_BLOOD), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
		assertEquals(0, est(at(Location.THEATRE_OF_BLOOD).tobEntryMode(true), DHIDE, BOWFA, TBOW, ANGUISH).getTotalCost());
	}

	@Test
	public void tombsOfAmascut()
	{
		assertEquals(0, est(at(Location.TOMBS_OF_AMASCUT).skulled(true), TBOW, SCYTHE).getTotalCost());
		DeathEstimate wipe = est(at(Location.TOMBS_OF_AMASCUT).skulled(true).toaDeathInvocations(true), TBOW, SCYTHE, BLOWPIPE);
		assertEquals(210_000, wipe.getTotalCost());
		assertTrue(wipe.isEstimate());
	}

	// --- safe deaths ---

	@Test
	public void safeDeathsCostNothing()
	{
		for (Location l : new Location[]{Location.INFERNO, Location.FIGHT_CAVE, Location.CHAMBERS_OF_XERIC,
			Location.NIGHTMARE_ZONE, Location.PEST_CONTROL, Location.LAST_MAN_STANDING})
		{
			DeathEstimate e = est(at(l).skulled(true), TBOW, SCYTHE, TORVA, LOOTING_BAG);
			assertEquals(l.name(), 0, e.getTotalCost());
			assertEquals(LocationKind.SAFE, e.getKind());
		}
	}

	@Test
	public void colosseumIsNotSafe()
	{
		assertEquals(LocationKind.GRAVE, Location.FORTIS_COLOSSEUM.getKind());
		assertTrue(est(at(Location.FORTIS_COLOSSEUM).skulled(true), TBOW).getTotalCost() > 0);
	}

	// --- Wilderness / PvP ---

	@Test
	public void wildernessPvmDeathIsAGraveDeath()
	{
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(30), DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE);
		assertFalse(e.isPvp());
		assertEquals(10_000, e.getTotalCost());
	}

	@Test
	public void pvpLosesEverythingUnprotected()
	{
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(10).killedByPlayer(true), DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE);
		assertTrue(e.isPvp());
		assertEquals(5_000_000 + 8_000, e.getTotalCost());
		assertEquals(1, qty(e, "Toxic blowpipe", Fate.TO_KILLER));
	}

	@Test
	public void breakablesBreakBelowLevel20()
	{
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(15).killedByPlayer(true).skulled(true),
			FIRE_CAPE, INFERNAL, AVERNIC);
		assertEquals(150_000 + 225_000 + 600_000, e.getTotalCost());
		assertEquals(1, qty(e, "Infernal cape", Fate.BROKEN));
	}

	@Test
	public void highTierBreakablesAreDestroyedAboveLevel20UnlessLocked()
	{
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(21).killedByPlayer(true).skulled(true),
			FIRE_CAPE, INFERNAL, INFERNAL_L);
		assertEquals(1, qty(e, "Fire cape", Fate.BROKEN));
		assertEquals(1, qty(e, "Infernal cape", Fate.DESTROYED));
		assertEquals(1, qty(e, "Infernal cape (l)", Fate.MANGLED));
		assertEquals(150_000 + 500_000, e.getTotalCost());
		assertTrue(e.isEstimate());
	}

	@Test
	public void breakablesAreProtectedByRepairValue()
	{
		// unskulled: avernic (600k repair) outranks the 8k d'hide
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(5).killedByPlayer(true), DHIDE, AVERNIC, FIRE_CAPE, BLOWPIPE);
		assertEquals(1, qty(e, "Avernic defender", Fate.KEPT));
		assertEquals(1, qty(e, "Black d'hide body", Fate.TO_KILLER));
	}

	@Test
	public void questRewardsAreBoughtBackAndOtherUntradeablesKept()
	{
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(5).killedByPlayer(true).skulled(true),
			BARROWS_GLOVES, GRACEFUL);
		assertEquals(130_000, e.getTotalCost());
		assertEquals(1, qty(e, "Graceful hood", Fate.GRAVE));
	}

	@Test
	public void ancientSceptreRepairUsesStaffPrice()
	{
		DeathItem sceptre = item(27624, "Ancient sceptre", 0, false);
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(5).killedByPlayer(true).skulled(true)
			.ancientStaffPrice(70_000), sceptre);
		assertEquals(270_000, e.getTotalCost());
	}

	@Test
	public void revenantCavesAreAlwaysPvp()
	{
		DeathEstimate e = est(at(Location.REVENANT_CAVES).wildernessLevel(25), DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE);
		assertTrue(e.isPvp());
		// items lost plus the 100k entry fee paid again
		assertEquals(5_108_000, e.getTotalCost());
		assertTrue(e.getBreakdown().stream().anyMatch(l -> "Cave fee".equals(l.getCompactLabel())
			&& l.getCoins() == 100_000));
	}

	@Test
	public void pvpWorldOutsideWilderness()
	{
		DeathEstimate e = est(at(Location.DEFAULT).pvpWorld(true).highRisk(true).protectItem(true).killedByPlayer(true),
			DHIDE, BOWFA, TBOW, ANGUISH, BLOWPIPE);
		assertEquals(3, e.getKeptSlots());
		assertEquals(5_008_000, e.getTotalCost());
	}

	@Test
	public void killedByPlayerOutsideWildernessIsPvm()
	{
		DeathEstimate e = est(at(Location.DEFAULT).killedByPlayer(true), BLOWPIPE);
		assertFalse(e.isPvp());
	}

	// --- tables ---

	@Test
	public void regionsMapToLocations()
	{
		assertEquals(Location.INFERNO, Location.fromRegion(9043));
		assertEquals(Location.VORKATH, Location.fromRegion(9023));
		assertEquals(Location.ZULRAH, Location.fromRegion(9007));
		assertEquals(Location.REVENANT_CAVES, Location.fromRegion(12958));
		assertEquals(Location.DEFAULT, Location.fromRegion(12850));
		assertEquals(Location.TOMBS_OF_AMASCUT, Location.fromName("tombs_of_amascut"));
	}

	@Test
	public void ruleTablesLookRight()
	{
		assertEquals(ItemRules.Kind.BREAKABLE, ItemRules.get(6570).getKind());
		assertEquals(600_000, ItemRules.get(22322).getCoins());
		assertTrue(ItemRules.get(21295).isHighTier());
		assertEquals(ItemRules.Kind.LOCKED_BREAKABLE, ItemRules.get(24224).getKind());
		assertEquals(ItemRules.Kind.ALWAYS_LOST, ItemRules.get(12789).getKind());
		assertEquals(ItemRules.Kind.ALWAYS_LOST_PVP, ItemRules.get(12791).getKind());
		assertEquals(ItemRules.Kind.ALWAYS_KEPT, ItemRules.get(13190).getKind());
	}

	// --- learner discounts from the game's own fee script ---

	@Test
	public void discountRegionsMatchTheFeeScript()
	{
		// gravestone_generic_fee_modifiers zones: mapsquare (x, z) -> region x << 8 | z
		assertEquals(Location.THE_WHISPERER, Location.fromRegion(37 << 8 | 99));
		assertEquals(Location.YAMA, Location.fromRegion(22 << 8 | 157));
		assertEquals(Location.YAMA, Location.fromRegion(23 << 8 | 157));
		assertEquals(Location.DOOM_OF_MOKHAIOTL, Location.fromRegion(20 << 8 | 149));
		assertEquals(Location.DOOM_OF_MOKHAIOTL, Location.fromRegion(53 << 8 | 100));
		assertEquals(Location.MAGGOT_KING, Location.fromRegion(45 << 8 | 125));
		assertEquals(Location.FRACTURED_ARCHIVE, Location.fromRegion(64 << 8 | 87));
	}

	@Test
	public void everyRegionBelongsToOnePlace()
	{
		java.util.Map<Integer, Location> seen = new java.util.HashMap<>();
		for (Location l : Location.values())
		{
			for (int r : l.getRegions())
			{
				Location prev = seen.put(r, l);
				assertTrue("region " + r + " is in " + prev + " and " + l, prev == null);
			}
		}
	}

	@Test
	public void learnerDiscountNotesSayWhereYouAre()
	{
		DeathEstimate learner = est(at(Location.YAMA).killCount(3), TBOW, SCYTHE, TORVA, BOWFA, ANGUISH);
		assertTrue(learner.getNotes().stream().anyMatch(n -> n.startsWith("Learner discount: 3 of 10 kills")));
		DeathEstimate done = est(at(Location.YAMA).killCount(10), TBOW, SCYTHE, TORVA, BOWFA, ANGUISH);
		assertEquals(200_000, done.getTotalCost());
		assertTrue(done.getNotes().stream().anyMatch(n -> n.startsWith("Learner discount used up")));
		assertEquals(50_000, learner.getTotalCost());
	}

	// --- special cases ---

	private static SpecialCase special(DeathEstimate e, String title)
	{
		for (SpecialCase c : e.getSpecialCases())
		{
			if (c.getTitle().equals(title))
			{
				return c;
			}
		}
		return null;
	}

	@Test
	public void skillcapeIsExplainedAsAnUntradeable()
	{
		DeathItem cape = item(9747, "Attack cape(t)", 59_400, false);
		DeathEstimate e = est(at(Location.DEFAULT), TBOW, SCYTHE, TORVA, cape);
		SpecialCase c = special(e, "Untradeable items");
		assertTrue(c != null && c.getItems().contains("Attack cape(t)"));
		assertTrue(c.getDetail().contains("Death's Office"));
		assertTrue(c.getDetail().contains("99k"));
		assertTrue(SpecialCases.isAccomplishmentCape("Quest point cape (t)"));
		assertTrue(SpecialCases.isAccomplishmentCape("Woodcut. cape"));
		assertFalse(SpecialCases.isAccomplishmentCape("Fire cape"));
		assertFalse(SpecialCases.isAccomplishmentCape("Obsidian cape"));
	}

	@Test
	public void deathbankUntradeablesWarnAboutTheNextDeath()
	{
		DeathItem cape = item(9747, "Attack cape(t)", 59_400, false);
		SpecialCase c = special(est(at(Location.VORKATH), TBOW, SCYTHE, TORVA, cape), "Untradeable items");
		assertTrue(c.getDetail().contains("before your next unsafe death"));
	}

	@Test
	public void pvpSpecialCases()
	{
		DeathItem slayer = item(11865, "Slayer helmet (i)", 0, false);
		DeathEstimate e = est(at(Location.DEFAULT).wildernessLevel(30).killedByPlayer(true).skulled(true),
			FIRE_CAPE, INFERNAL, INFERNAL_L, BARROWS_GLOVES, LOOTING_BAG, slayer, BOND);
		assertTrue(special(e, "Broken (still yours)").getItems().contains("Fire cape (repair 150k)"));
		assertTrue(special(e, "Lost for good").getItems().contains("Infernal cape"));
		assertTrue(special(e, "Mangled (still yours)").getItems().contains("Infernal cape (l)"));
		assertTrue(special(e, "Buy it again").getItems().get(0).contains("Culinaromancer's Chest"));
		assertTrue(special(e, "Deleted").getDetail().contains("looting bag's contents"));
		assertTrue(special(e, "Slayer helmet").getItems().contains("Slayer helmet (i)"));
		assertEquals(1, qty(e, "Slayer helmet (i)", Fate.DESTROYED));
		assertFalse(special(e, "Lost for good").getItems().contains("Slayer helmet (i)"));
		assertTrue(special(e, "Always kept").getItems().contains("Old school bond"));
	}

	@Test
	public void safeDeathHasNoSpecialCases()
	{
		assertTrue(est(at(Location.INFERNO), INFERNAL, LOOTING_BAG).getSpecialCases().isEmpty());
	}

	// --- search ---

	private static String first(String q)
	{
		List<Places.Target> r = Places.search(q, 5);
		return r.isEmpty() ? null : r.get(0).getLabel();
	}

	/**
	 * Every boss on the hiscores must be searchable by its hiscore name. RuneLite adds new bosses to
	 * {@link HiscoreSkill} when Jagex does, and the weekly build uses the latest RuneLite, so a new boss fails this
	 * test until someone checks its death rules on the wiki and adds it to {@link Places}.
	 */
	@Test
	public void everyHiscoreBossIsSearchable()
	{
		List<String> missing = new ArrayList<>();
		for (HiscoreSkill skill : HiscoreSkill.values())
		{
			if (skill.getType() != HiscoreSkillType.BOSS)
			{
				continue;
			}
			String want = Places.norm(skill.getName());
			List<Places.Target> top = Places.search(skill.getName(), 1);
			boolean ok = !top.isEmpty() && (Places.norm(top.get(0).getLabel()).equals(want)
				|| top.get(0).getKeywords().stream().anyMatch(k -> Places.norm(k).equals(want)));
			if (!ok)
			{
				missing.add(skill.getName() + (top.isEmpty() ? "" : " (got " + top.get(0).getLabel() + ")"));
			}
		}
		assertTrue("Add these bosses to Places after checking their death rules: " + missing, missing.isEmpty());
	}

	@Test
	public void wildernessBossesSimulateTheirLevel()
	{
		Places.Target callisto = Places.search("callisto", 1).get(0);
		assertEquals(40, callisto.getWildernessLevel());
		for (Places.Target t : Places.all())
		{
			if (t.getWildernessLevel() > 0 && !t.getLabel().startsWith("Wilderness"))
			{
				assertTrue(t.getLabel(), t.getWildernessLevel() > ItemRules.DEEP_WILDERNESS_LEVEL);
			}
		}
	}

	@Test
	public void searchFindsBossesFuzzily()
	{
		assertEquals("Vorkath", first("vork"));
		assertEquals("Vorkath", first("vorkth"));
		assertEquals("Grotesque Guardians", first("gg"));
		assertEquals("Grotesque Guardians", first("dusk"));
		assertEquals("Theatre of Blood", first("tob"));
		assertEquals("Alchemical Hydra", first("hydra"));
		assertEquals("Inferno", first("zuk"));
		assertEquals("Cerberus", first("cerb"));
		assertEquals("Doom of Mokhaiotl", first("doom"));
		assertEquals("Kree'arra", first("kreearra"));
		assertTrue(first("wildy").startsWith("Wilderness"));
		assertEquals("Blue Moon", first("blue moon"));
		assertEquals("Eclipse Moon", first("eclipse"));
		assertEquals("Perilous Moons", first("perilous"));
		assertEquals("Dagannoth Kings", first("rex"));
		assertEquals("The Royal Titans", first("branda"));
		assertEquals("Barrows", first("dharok"));
		assertEquals("The Gauntlet", first("cg"));
		assertEquals("Thermonuclear smoke devil", first("thermy"));
		assertEquals("Callisto", first("callisto"));
		assertTrue(Places.search("", 5).isEmpty());
		assertTrue(Places.search("qqqqzz", 5).isEmpty());
	}

	@Test
	public void shortCoins()
	{
		assertEquals("950", DeathCostEngine.shortCoins(950));
		assertEquals("1.2k", DeathCostEngine.shortCoins(1_234));
		assertEquals("100k", DeathCostEngine.shortCoins(100_000));
		assertEquals("1.5m", DeathCostEngine.shortCoins(1_500_000));
	}
}
