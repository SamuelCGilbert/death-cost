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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Explains the items whose death rules aren't "kept, or reclaimed for the normal fee".
 *
 * <p>Sources (OSRS Wiki, read 2026-12-27): "Items Kept on Death" (mechanics table, scenarios, exceptions),
 * "(broken)", "(mangled)", "(l)", "Grave", "Death's Office", "PvP world", "Ultimate Ironman Mode" and
 * "Cape of Accomplishment" (99,000 coins from the NPC who sells each cape).
 */
public final class SpecialCases
{
	private static final Pattern ACCOMPLISHMENT_CAPE = Pattern.compile("(attack|strength|defence|ranging|prayer|magic"
		+ "|runecraft|hitpoints|agility|herblore|thieving|crafting|fletching|slayer|construct\\.|mining|smithing"
		+ "|fishing|cooking|firemaking|woodcut\\.|farming|hunter|sailing|quest point|music|achievement diary)"
		+ " cape ?(\\(t\\))?");

	/** Where PvP rebuy items are sold again ("Barrows gloves", "Perdu"). */
	private static final Map<String, String> REBUY_FROM = new HashMap<>();

	static
	{
		REBUY_FROM.put("Barrows gloves", "Culinaromancer's Chest");
		REBUY_FROM.put("Barrelchest anchor", "Perdu");
	}

	private static final String REPAIR_WHERE = "use it on Perdu, Chris, or an armour stand at a PvP-world respawn point";

	private SpecialCases()
	{
	}

	public static boolean isAccomplishmentCape(String name)
	{
		return name != null && ACCOMPLISHMENT_CAPE.matcher(name.toLowerCase(Locale.ROOT).trim()).matches();
	}

	public static boolean isSlayerHelmet(String name)
	{
		return name != null && name.toLowerCase(Locale.ROOT).contains("slayer helmet");
	}

	static List<SpecialCase> build(List<ItemOutcome> outcomes, DeathScenario s)
	{
		boolean pvp = s.isPvpDeath();
		List<String> destroyed = new ArrayList<>();
		List<String> slayerHelms = new ArrayList<>();
		List<String> mangled = new ArrayList<>();
		List<String> broken = new ArrayList<>();
		List<String> rebuy = new ArrayList<>();
		List<String> deleted = new ArrayList<>();
		List<String> untradeable = new ArrayList<>();
		List<String> alwaysKept = new ArrayList<>();
		boolean lootingBag = false;
		boolean pvpPouch = false;
		boolean lockedKept = false;
		boolean cape = false;
		Fate untradeableFate = null;

		for (ItemOutcome o : outcomes)
		{
			ItemRules.Rule rule = ItemRules.get(o.getId());
			ItemRules.Kind kind = rule == null ? null : rule.getKind();
			String name = o.getName() + (o.getQuantity() > 1 ? " x" + o.getQuantity() : "");
			switch (o.getFate())
			{
				case DESTROYED:
					if (pvp && isSlayerHelmet(o.getName()))
					{
						slayerHelms.add(name);
					}
					else
					{
						destroyed.add(name);
					}
					break;
				case MANGLED:
					mangled.add(name);
					break;
				case BROKEN:
					broken.add(name + " (repair " + DeathCostEngine.shortCoins(o.getCost()) + ")");
					break;
				case REBUY:
					String from = rule == null ? null : REBUY_FROM.get(rule.getName());
					rebuy.add(name + ": " + (from == null ? "" : from + ", ") + DeathCostEngine.shortCoins(o.getCost()));
					break;
				case DELETED:
					deleted.add(name);
					lootingBag |= rule != null && "Looting bag".equals(rule.getName());
					pvpPouch |= kind == ItemRules.Kind.ALWAYS_LOST_PVP;
					break;
				case ALWAYS_KEPT:
					alwaysKept.add(name);
					lockedKept |= kind == ItemRules.Kind.LOCKED_BREAKABLE;
					break;
				case GRAVE:
				case DEATHBANK:
				case GROUND:
					if (!o.isTradeable())
					{
						untradeable.add(name);
						untradeableFate = o.getFate();
						cape |= isAccomplishmentCape(o.getName());
					}
					break;
				default:
					break;
			}
		}

		List<SpecialCase> cases = new ArrayList<>();
		if (!destroyed.isEmpty())
		{
			cases.add(new SpecialCase("Lost for good", s.isHighRisk()
				? "High-risk world: untradeables \"usually turn into coins\" for the killer (PvP world). Expect to earn "
				+ "them again. This loss has no coin price, so it isn't in the total."
				: "Unlocked high-tier untradeables are lost above level 20 Wilderness, and the killer gets a few coins. "
				+ "You'd have to earn them again (for example, the Inferno for an infernal cape). Locking one at Perdu "
				+ "(a trouver parchment and 500k) makes it mangled instead of lost. Not in the total: there is no "
				+ "coin price.", destroyed));
		}
		if (!slayerHelms.isEmpty())
		{
			cases.add(new SpecialCase("Slayer helmet",
				"The killer gets a black mask, the imbue cost is refunded to you, and the other parts are lost. "
				+ "Rebuilding it isn't priced here.", slayerHelms));
		}
		if (!mangled.isEmpty())
		{
			cases.add(new SpecialCase("Mangled (still yours)",
				"Locked items stay in your inventory as (mangled) and keep their lock. Repairing costs 500k each: "
				+ REPAIR_WHERE + ".", mangled));
		}
		if (!broken.isEmpty())
		{
			cases.add(new SpecialCase("Broken (still yours)",
				"Stays in your inventory as (broken), and the killer gets the repair cost in coins. To repair it, "
				+ REPAIR_WHERE + ".", broken));
		}
		if (!rebuy.isEmpty())
		{
			cases.add(new SpecialCase("Buy it again",
				"Quest rewards with combat stats turn into coins for the killer. You buy them again:", rebuy));
		}
		if (!deleted.isEmpty())
		{
			String detail = "Deleted on death, even if it would have been kept. You need to get a new one.";
			if (lootingBag)
			{
				detail += " The looting bag's contents are treated like any other carried item.";
			}
			if (pvpPouch)
			{
				detail += " Rune and bolt pouches are only deleted on PvP deaths; a locked (l) rune pouch is kept.";
			}
			cases.add(new SpecialCase("Deleted", detail, deleted));
		}
		if (!untradeable.isEmpty())
		{
			String detail;
			if (pvp)
			{
				detail = "Untradeables with no PvP rule don't go to the killer. They go to your grave (above level 20, "
					+ "ones with no combat use stay with you). Reclaim them as usual.";
			}
			else if (untradeableFate == Fate.GROUND)
			{
				detail = "Ultimate ironman: these drop on the ground with everything else and are gone after 60 "
					+ "minutes. Inside an instance the pile is outside it.";
			}
			else if (untradeableFate == Fate.DEATHBANK)
			{
				detail = "These go to the retrieval service with your other items. Collect them before your next "
					+ "unsafe death, or they're deleted.";
			}
			else
			{
				detail = "These go to your grave like everything else: free to reclaim if worth under 100k. After 15 "
					+ "minutes they wait at Death's Office instead. The wiki also says untradeables stay with you in "
					+ "an instance with no retrieval service (e.g. Kraken, Corporeal Beast).";
			}
			if (cape)
			{
				detail += " A cape of accomplishment lost for good can be bought again for 99k from the NPC who "
					+ "sells it.";
			}
			cases.add(new SpecialCase("Untradeable items", detail, untradeable));
		}
		if (!alwaysKept.isEmpty())
		{
			cases.add(new SpecialCase("Always kept",
				"Kept on this death without using one of your kept slots."
				+ (lockedKept ? " Locked (l) items stay with you, still equipped, on any PvM death." : ""),
				alwaysKept));
		}
		return Collections.unmodifiableList(cases);
	}
}
