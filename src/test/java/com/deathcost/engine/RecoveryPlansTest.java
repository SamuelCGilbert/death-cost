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
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RecoveryPlansTest
{
	private static final List<DeathItem> GEAR = Arrays.asList(
		new DeathItem(20997, "Twisted bow", 1, 1_400_000_000L, true),
		new DeathItem(22325, "Scythe of vitur", 1, 900_000_000L, true),
		new DeathItem(26382, "Torva full helm", 1, 250_000_000L, true),
		new DeathItem(12926, "Toxic blowpipe", 1, 5_000_000L, true),
		new DeathItem(2552, "Ring of dueling(8)", 1, 1_000L, true));

	private static RecoveryPlan plan(Places.Target target, Tile here, boolean instance, Tile grave)
	{
		DeathScenario s = DeathScenario.builder().location(target == null ? Location.DEFAULT : target.getLocation())
			.wildernessLevel(target == null ? 0 : target.getWildernessLevel()).build();
		return RecoveryPlans.spot(DeathCostEngine.estimate(GEAR, s), s, target, here, instance, grave);
	}

	private static Places.Target place(String query)
	{
		return Places.search(query, 1).get(0);
	}

	@Test
	public void safeDeathsHaveNothingToRecover()
	{
		assertEquals(RecoveryPlan.Status.NOTHING_TO_RECOVER, plan(place("inferno"), null, false, null).getStatus());
	}

	@Test
	public void retrievalDeathsGoToTheRetrievalPoint()
	{
		RecoveryPlan p = plan(place("vorkath"), null, false, null);
		assertEquals(RecoveryPlan.Status.ASKING, p.getStatus());
		assertTrue(p.getSpot().isRetrieval());
		assertEquals(2, p.getSpot().getTiles().size());
		assertTrue(p.getSpot().getWhere().startsWith("Torfinn"));
	}

	@Test
	public void lobbyRespawnsNeedNoTrip()
	{
		assertEquals(RecoveryPlan.Status.BESIDE_GRAVE, plan(place("yama"), null, false, null).getStatus());
		assertEquals(RecoveryPlan.Status.BESIDE_GRAVE, plan(place("colosseum"), null, false, null).getStatus());
	}

	@Test
	public void instancedBossesUseTheEntrance()
	{
		RecoveryPlan p = plan(place("cerberus"), null, false, null);
		assertEquals(RecoverySpot.Kind.GRAVE_OUTSIDE, p.getSpot().getKind());
		assertEquals(Tile.of(2873, 9847, 0), p.getSpot().getTiles().get(0));
	}

	@Test
	public void unknownSpotsSaySo()
	{
		RecoveryPlan duke = plan(place("duke"), null, false, null);
		assertEquals(RecoveryPlan.Status.NO_SPOT, duke.getStatus());
		assertTrue(duke.getSpot().getWhere().contains("asylum gates"));
		RecoveryPlan slayer = plan(place("slayer task"), null, false, null);
		assertEquals(RecoveryPlan.Status.NO_SPOT, slayer.getStatus());
		assertTrue(slayer.getReason().contains("Pick a boss"));
	}

	@Test
	public void hereIsWhereYouStandOrOutsideTheInstance()
	{
		Tile here = Tile.of(3200, 3200, 0);
		RecoveryPlan open = plan(null, here, false, null);
		assertEquals(here, open.getSpot().getTiles().get(0));
		assertTrue(open.getSpot().isExact());
		RecoveryPlan instance = plan(null, here, true, null);
		assertEquals(RecoverySpot.Kind.GRAVE_OUTSIDE, instance.getSpot().getKind());
		assertFalse(instance.getSpot().isExact());
	}

	@Test
	public void aGraveStillUpTakesTheNewItems()
	{
		Tile grave = Tile.of(3100, 3500, 0);
		RecoveryPlan p = plan(place("cerberus"), Tile.of(1, 1, 0), false, grave);
		assertEquals(grave, p.getSpot().getTiles().get(0));
		// but not in the Wilderness, where the grave moves to the new death
		RecoveryPlan wild = RecoveryPlans.spot(monsterKill(place("callisto")), monsterScenario(place("callisto")),
			place("callisto"), null, false, grave);
		assertEquals(Tile.of(3291, 3849, 0), wild.getSpot().getTiles().get(0));
	}

	private static DeathScenario monsterScenario(Places.Target t)
	{
		return DeathScenario.builder().location(t.getLocation()).wildernessLevel(t.getWildernessLevel())
			.killedByPlayer(false).build();
	}

	private static DeathEstimate monsterKill(Places.Target t)
	{
		return DeathCostEngine.estimate(GEAR, monsterScenario(t));
	}

	@Test
	public void playerKillsHaveNothingToRecover()
	{
		Places.Target callisto = place("callisto");
		DeathScenario pk = monsterScenario(callisto).toBuilder().killedByPlayer(true).build();
		RecoveryPlan p = RecoveryPlans.spot(DeathCostEngine.estimate(GEAR, pk), pk, callisto, null, false, null);
		assertEquals(RecoveryPlan.Status.NOTHING_TO_RECOVER, p.getStatus());
	}

	/** Every boss in the search has a known spot or says why not, so a new boss can't be silently missing. */
	@Test
	public void everyPlaceHasASpotOrAReason()
	{
		List<String> missing = new ArrayList<>();
		for (Places.Target t : Places.all())
		{
			if (t.getLocation().getKind() == LocationKind.SAFE || t.getLocation().getKind() == LocationKind.ALWAYS_PVP
				|| t.getLabel().startsWith("Wilderness,") || t.getLabel().startsWith("Slayer task"))
			{
				continue;
			}
			if (RecoverySpots.forTarget(t) == null)
			{
				missing.add(t.getLabel());
			}
		}
		assertTrue("No recovery spot for: " + missing, missing.isEmpty());
	}

	@Test
	public void tilesPackLikeTheGame()
	{
		Tile t = Tile.of(3221, 3218, 1);
		assertEquals(t, Tile.unpack(t.pack()));
		assertEquals(null, Tile.unpack(-1));
		assertEquals(Integer.MAX_VALUE, t.distanceTo(Tile.of(3221, 3218, 0)));
	}

	@Test
	public void routeTeleportsThatYouWouldLoseAreMarked()
	{
		List<DeathItem> gear = new ArrayList<>(GEAR);
		gear.add(new DeathItem(9790, "Construct. cape(t)", 1, 99_000L, false));
		DeathEstimate e = DeathCostEngine.estimate(gear, DeathScenario.builder().build());
		List<RecoveryPlan.Step> steps = Arrays.asList(
			new RecoveryPlan.Step(RecoveryPlan.StepKind.TRAVEL, "Construction cape: Tele to POH"),
			new RecoveryPlan.Step(RecoveryPlan.StepKind.TRAVEL, "Ring of dueling: Castle Wars"),
			new RecoveryPlan.Step(RecoveryPlan.StepKind.TRAVEL, "Varrock Teleport"));
		List<RecoveryPlan.Step> marked = RecoveryPlans.markLostItems(steps, e.getItems(), null);
		assertEquals("Construct. cape", marked.get(0).getLostItem());
		assertEquals(null, marked.get(0).getSpareInBank());
		assertEquals("Ring of dueling", marked.get(1).getLostItem());
		// a spell is never an item, even with a same-named tablet lost
		assertEquals(null, marked.get(2).getLostItem());
		// a spare in the bank is noted
		Set<String> bank = new HashSet<>(Collections.singletonList("construct. cape"));
		assertEquals(Boolean.TRUE, RecoveryPlans.markLostItems(steps, e.getItems(), bank).get(0).getSpareInBank());
		assertEquals(Boolean.FALSE, RecoveryPlans.markLostItems(steps, e.getItems(), bank).get(1).getSpareInBank());
		// a kept item is still on you
		List<ItemOutcome> kept = Collections.singletonList(new ItemOutcome(2552, "Ring of dueling(8)", 1, Fate.KEPT,
			1000, 0, true));
		assertEquals(null, RecoveryPlans.markLostItems(steps, kept, null).get(1).getLostItem());
	}

	@Test
	public void gameItemNamesMatchShortestPathNames()
	{
		assertTrue(RecoveryPlans.sameItem("construct. cape", "construction cape"));
		assertTrue(RecoveryPlans.sameItem("woodcut. cape", "woodcutting cape"));
		assertTrue(RecoveryPlans.sameItem("ardougne cloak 4", "ardougne cloak"));
		assertTrue(RecoveryPlans.sameItem("teleport to house", "teleport to house tablet"));
		assertFalse(RecoveryPlans.sameItem("karamja gloves 4", "k"));
		assertFalse(RecoveryPlans.sameItem("knife", "k"));
		assertFalse(RecoveryPlans.sameItem("ring of wealth", "ring of dueling"));
	}

	@Test
	public void eachMoonHasItsOwnLobby()
	{
		// standing in a moon lobby, the plan can still fall back to the Cam Torum entrance
		RecoveryPlan here = plan(null, Tile.of(1441, 9655, 0), false, null);
		assertEquals(Tile.of(1436, 3128, 0), here.getSpot().getFallbackTiles().get(0));
		assertEquals(Tile.of(1440, 9656, 0), plan(place("blue moon"), null, false, null).getSpot().getTiles().get(0));
		assertEquals(Tile.of(1414, 9632, 0), plan(place("blood moon"), null, false, null).getSpot().getTiles().get(0));
	}

	@Test
	public void respawnNamesMatchShortestPath()
	{
		assertEquals(Respawn.PRIFDDINAS, Respawn.fromName("PRIFDDINAS"));
		assertEquals(Respawn.FEROX_ENCLAVE, Respawn.fromName("Ferox Enclave"));
		assertNotNull(Respawn.LUMBRIDGE.getTile());
		assertEquals(null, Respawn.fromName("nowhere"));
	}
}
