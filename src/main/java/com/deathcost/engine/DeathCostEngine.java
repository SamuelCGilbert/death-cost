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
import java.util.Comparator;
import java.util.List;

/**
 * Works out the coins a death actually costs. Pure: no client calls, so other plugins' requests and unit tests use
 * the same code. Rules: OSRS Wiki, "Items Kept on Death", "Death/Item Recovery Fees", "Item Retrieval Service",
 * "(broken)", "Wilderness", "PvP world" and "Ultimate Ironman Mode", read 2026-12-27.
 */
public final class DeathCostEngine
{
	/** Revenant Caves entry fee (OSRS Wiki, Revenant Caves). */
	static final long REVENANT_CAVE_FEE = 100_000;

	private DeathCostEngine()
	{
	}

	/** Items kept by default (OSRS Wiki, "Items Kept on Death"). */
	public static final int DEFAULT_KEPT = 3;

	public static int keptSlots(DeathScenario s)
	{
		if (s.getAccountType().isUltimate())
		{
			// UIM keep nothing, even with Protect Item ("Ultimate Ironman Mode", death mechanics)
			return 0;
		}
		int kept = s.isSkulled() ? 0 : DEFAULT_KEPT;
		if (s.isProtectItem() && !s.isHighRisk())
		{
			// Protect Item can't be used on high-risk worlds ("PvP world")
			kept++;
		}
		return kept;
	}

	public static DeathEstimate estimate(List<DeathItem> items, DeathScenario s)
	{
		Location loc = s.getLocation();
		boolean pvp = s.isPvpDeath();
		boolean uim = s.getAccountType().isUltimate();
		List<String> notes = new ArrayList<>();

		if (!pvp && loc.getKind() == LocationKind.SAFE)
		{
			List<ItemOutcome> kept = new ArrayList<>();
			for (DeathItem i : items)
			{
				kept.add(out(i, i.getQuantity(), Fate.KEPT, i.stackValue(), 0));
			}
			notes.add("Safe death: you respawn with every item (OSRS Wiki, " + loc.getWikiPage() + ").");
			return new DeathEstimate(loc.getDisplayName() + " (safe)", LocationKind.SAFE, false, 0,
				Collections.emptyList(), Collections.emptyList(), kept, 0, 0, false, notes, Collections.emptyList());
		}

		int slots = keptSlots(s);
		List<ItemOutcome> outcomes = new ArrayList<>();
		List<Candidate> candidates = new ArrayList<>();

		for (int idx = 0; idx < items.size(); idx++)
		{
			DeathItem item = items.get(idx);
			if (item.getQuantity() <= 0)
			{
				continue;
			}
			ItemRules.Rule rule = ItemRules.get(item.getId());
			ItemRules.Kind kind = rule == null ? null : rule.getKind();

			if (kind == ItemRules.Kind.ALWAYS_LOST || (kind == ItemRules.Kind.ALWAYS_LOST_PVP && pvp))
			{
				outcomes.add(out(item, item.getQuantity(), Fate.DELETED,
					item.stackValue(), item.stackValue()));
				continue;
			}
			boolean alwaysKept = kind == ItemRules.Kind.ALWAYS_KEPT
				|| (!uim && kind == ItemRules.Kind.ALWAYS_KEPT_PVM && !pvp)
				|| (!uim && kind == ItemRules.Kind.ALWAYS_KEPT_PVP && pvp)
				// locked (l) items stay with the player on any PvM death ("(l)")
				|| (!uim && kind == ItemRules.Kind.LOCKED_BREAKABLE && !pvp);
			if (alwaysKept)
			{
				outcomes.add(out(item, item.getQuantity(), Fate.ALWAYS_KEPT,
					item.stackValue(), 0));
				continue;
			}
			long deathValue = item.getUnitPrice();
			if (pvp && (kind == ItemRules.Kind.BREAKABLE || kind == ItemRules.Kind.LOCKED_BREAKABLE))
			{
				// the game protects breakables by their repair price (RuneLite's old Items Kept on Death plugin)
				deathValue = Math.max(deathValue, repairCost(rule, s));
			}
			candidates.add(new Candidate(idx, item, rule, deathValue));
		}

		// most valuable first; ties keep inventory order (wiki: "starting from the top left")
		candidates.sort(Comparator.comparingLong((Candidate c) -> c.deathValue).reversed()
			.thenComparingInt(c -> c.index));

		int slotsLeft = slots;
		long risked = 0;
		List<ItemOutcome> reclaim = new ArrayList<>();
		List<String> destroyed = new ArrayList<>();
		boolean untradeableUnknown = false;

		for (Candidate c : candidates)
		{
			DeathItem item = c.item;
			int qty = item.getQuantity();
			if (slotsLeft > 0)
			{
				int keep = Math.min(slotsLeft, qty);
				slotsLeft -= keep;
				qty -= keep;
				outcomes.add(out(item, keep, Fate.KEPT, keep * item.getUnitPrice(), 0));
			}
			if (qty == 0)
			{
				continue;
			}
			long value = qty * item.getUnitPrice();
			risked += value;
			ItemOutcome o;
			if (pvp)
			{
				o = pvpOutcome(item, qty, value, c.rule, s, destroyed);
				if (o == null)
				{
					untradeableUnknown = true;
					o = out(item, qty, Fate.DESTROYED, value, 0);
					destroyed.add(item.getName());
				}
			}
			else if (loc.getKind() == LocationKind.RETRIEVAL || loc.getKind() == LocationKind.RETRIEVAL_TIERED)
			{
				o = out(item, qty, Fate.DEATHBANK, value, 0);
				reclaim.add(o);
			}
			else if (uim)
			{
				o = out(item, qty, Fate.GROUND, value, 0);
			}
			else
			{
				o = out(item, qty, Fate.GRAVE, value, 0);
				reclaim.add(o);
			}
			outcomes.add(o);
		}

		List<CostLine> breakdown = new ArrayList<>();
		List<CostLine> alternatives = new ArrayList<>();
		String context;

		long deleted = sum(outcomes, Fate.DELETED);
		if (deleted > 0)
		{
			breakdown.add(new CostLine("Always-lost items", "Deleted", deleted, false));
		}

		if (pvp)
		{
			context = pvpContext(s, loc);
			addLine(breakdown, "Lost to the killer", "Lost to killer", sum(outcomes, Fate.TO_KILLER), false);
			addLine(breakdown, "Repairs for broken items", "Repairs", sum(outcomes, Fate.BROKEN), hasSceptre(outcomes));
			addLine(breakdown, "Repairs for mangled items (500k each)", "Mangled gear", sum(outcomes, Fate.MANGLED), false);
			addLine(breakdown, "Buying back quest rewards", "Buyback", sum(outcomes, Fate.REBUY), true);
			if (loc == Location.REVENANT_CAVES)
			{
				// "Upon dying to anything inside the caves (including monsters), the fee will be lost and must be
				// repaid before re-entering" (OSRS Wiki, Revenant Caves, rev 15444065, read 2026-12-29)
				breakdown.add(new CostLine("Cave entry fee, paid again to go back in", "Cave fee",
					REVENANT_CAVE_FEE, false));
			}
			if (!destroyed.isEmpty())
			{
				breakdown.add(new CostLine("Destroyed untradeables (no coin price): " + String.join(", ", destroyed),
					"Unpriced losses", 0, true));
				notes.add("Destroyed untradeables must be earned again; they have no coin price, so they add 0 here.");
			}
			if (untradeableUnknown && s.isHighRisk())
			{
				notes.add("High-risk world: untradeables \"usually turn into coins\" for the killer; their loss isn't priced.");
			}
			if (s.getWildernessLevel() > ItemRules.DEEP_WILDERNESS_LEVEL)
			{
				notes.add("Above level 20: unlocked infernal capes, Dizana's quivers, void and fighter torsos are lost.");
			}
			notes.add("Charges, ornament kits and untradeable attachments may add to the loss; they aren't counted.");
		}
		else
		{
			context = pvmFees(s, loc, uim, reclaim, breakdown, alternatives, notes);
			if (s.getWildernessLevel() > 0)
			{
				notes.add("In the Wilderness, food, potions and phoenix necklaces are dropped, not sent to the grave.");
			}
		}

		if (loc.getKind() != LocationKind.SAFE)
		{
			notes.add("An unsafe death also deletes anything already in a retrieval service (deathbank).");
		}

		long total = 0;
		boolean estimate = false;
		for (CostLine l : breakdown)
		{
			total += l.getCoins();
			estimate |= l.isEstimate();
		}
		return new DeathEstimate(context, loc.getKind(), pvp, total, breakdown, alternatives, outcomes, risked, slots,
			estimate, notes, SpecialCases.build(outcomes, s));
	}

	private static String pvmFees(DeathScenario s, Location loc, boolean uim, List<ItemOutcome> reclaim,
		List<CostLine> breakdown, List<CostLine> alternatives, List<String> notes)
	{
		boolean iron = s.getAccountType().getsIronmanDiscount();
		switch (loc.getKind())
		{
			case RETRIEVAL:
			{
				long fee = loc.getRetrievalFee();
				String why = null;
				if (loc == Location.ZULRAH)
				{
					if (uim)
					{
						fee = 0;
						why = "free for ultimate ironmen";
					}
					else if (s.getKillCount() == null)
					{
						notes.add("Zulrah is free below 50 kills; your kill count isn't known yet, so 100k is assumed.");
					}
					else if (s.getKillCount() < Location.ZULRAH_FREE_BELOW_KC)
					{
						fee = 0;
						why = "free below 50 kills";
					}
				}
				if (loc == Location.THEATRE_OF_BLOOD)
				{
					if (s.isTobEntryMode())
					{
						fee = 0;
						why = "Entry Mode is free";
					}
					else
					{
						notes.add("Theatre of Blood: Entry Mode is free; on a full team wipe your untradeables go in the chest too.");
					}
				}
				if (loc == Location.VOLCANIC_MINE)
				{
					notes.add("Volcanic Mine retrieval costs 150 numulite, not coins.");
				}
				if (reclaim.isEmpty())
				{
					fee = 0;
					why = "nothing to retrieve";
				}
				breakdown.add(new CostLine("Retrieval fee" + (why == null ? "" : " (" + why + ")"),
					why != null ? why : loc == Location.VOLCANIC_MINE ? "150 numulite" : "Item retrieval", fee, false));
				return loc.getDisplayName() + " (retrieval " + shortCoins(loc.getRetrievalFee()) + ")";
			}
			case RETRIEVAL_TIERED:
			{
				if (!s.isToaDeathInvocations())
				{
					breakdown.add(new CostLine("No death invocations: unlimited attempts", "Unlimited attempts", 0, false));
					notes.add("With a limited-attempts invocation, a team wipe sends items to the chest for up to 500k.");
					return loc.getDisplayName() + " (no death invocations)";
				}
				long fee = Fees.grave(reclaim, iron);
				breakdown.add(new CostLine("Retrieval fee (grave tiers, up to 500k)", "Team wipe", fee, true));
				notes.add("Tombs of Amascut: the fee only applies when the whole team dies with no attempts left.");
				return loc.getDisplayName() + " (team wipe)";
			}
			default:
			{
				String name = loc == Location.DEFAULT ? (s.getWildernessLevel() > 0
					? "Wilderness level " + s.getWildernessLevel() + ", killed by a monster" : "Grave") : loc.getDisplayName();
				if (uim)
				{
					breakdown.add(new CostLine("Items dropped on the ground (60 min, free)", "Ground pile (60 min)", 0, false));
					notes.add("Ultimate ironmen keep nothing; inside instances the pile is outside the instance.");
					return name + " (UIM death pile)";
				}
				long grave = Fees.grave(reclaim, iron);
				long office = Fees.deathsOffice(reclaim, iron);
				Location.Discount d = loc.getDiscount();
				String gLabel = "Grave fee";
				if (d != null)
				{
					Integer kc = s.getKillCount();
					long dGrave = Fees.applyPercentOff(grave, d.getPercentOff());
					if (kc == null)
					{
						notes.add(d.getPercentOff() + "% off until " + d.getThreshold() + " " + d.getUnit()
							+ "; your count isn't known, so the full fee is shown (" + shortCoins(dGrave) + " with it).");
					}
					else if (kc < d.getThreshold())
					{
						grave = dGrave;
						office = Fees.applyPercentOff(office, d.getPercentOff());
						gLabel += ", " + d.getPercentOff() + "% learner discount";
						notes.add("Learner discount: " + kc + " of " + d.getThreshold() + " " + d.getUnit()
							+ " so far. It doesn't apply if an earlier grave is still up when you die (they merge).");
					}
					else
					{
						notes.add("Learner discount used up (" + kc + " " + d.getUnit() + ", it ends at "
							+ d.getThreshold() + ").");
					}
				}
				boolean stackEstimate = false;
				for (ItemOutcome o : reclaim)
				{
					stackEstimate |= o.getQuantity() > 1 && o.getValue() >= Fees.FREE_BELOW;
				}
				breakdown.add(new CostLine(gLabel, "Grave fee", grave, stackEstimate));
				alternatives.add(new CostLine("Death's Office (after 15 min)", "Death's Office", office, stackEstimate));
				if (stackEstimate)
				{
					notes.add("Stacks are valued as one item for fees (inferred from the wiki's glory note).");
				}
				if (iron)
				{
					notes.add("Ironman: grave and Death's Office fees are halved.");
				}
				return name;
			}
		}
	}

	private static ItemOutcome pvpOutcome(DeathItem item, int qty, long value, ItemRules.Rule rule, DeathScenario s,
		List<String> destroyed)
	{
		ItemRules.Kind kind = rule == null ? null : rule.getKind();
		boolean deep = s.getWildernessLevel() > ItemRules.DEEP_WILDERNESS_LEVEL;
		if (kind == ItemRules.Kind.BREAKABLE)
		{
			if (rule.isHighTier() && deep)
			{
				destroyed.add(item.getName());
				return out(item, qty, Fate.DESTROYED, value, 0);
			}
			return out(item, qty, Fate.BROKEN, value, qty * repairCost(rule, s));
		}
		if (kind == ItemRules.Kind.LOCKED_BREAKABLE)
		{
			if (rule.isHighTier() && deep)
			{
				return out(item, qty, Fate.MANGLED, value, qty * ItemRules.MANGLED_REPAIR);
			}
			return out(item, qty, Fate.BROKEN, value, qty * repairCost(rule, s));
		}
		if (kind == ItemRules.Kind.PVP_REBUY)
		{
			return out(item, qty, Fate.REBUY, value, qty * rule.getCoins());
		}
		if (item.isTradeable())
		{
			return out(item, qty, Fate.TO_KILLER, value, value);
		}
		if (SpecialCases.isSlayerHelmet(item.getName()))
		{
			// the killer gets a black mask, the imbue is refunded, the other parts are lost ("Items Kept on Death")
			destroyed.add(item.getName());
			return out(item, qty, Fate.DESTROYED, value, 0);
		}
		if (s.isHighRisk())
		{
			return null;
		}
		// other untradeables are kept or go to the grave (2026-06-17 Trouver rework, "Wilderness")
		return out(item, qty, Fate.GRAVE, value, 0);
	}

	private static ItemOutcome out(DeathItem item, int qty, Fate fate, long value, long cost)
	{
		return new ItemOutcome(item.getId(), item.getName(), qty, fate, value, cost, item.isTradeable());
	}

	static long repairCost(ItemRules.Rule rule, DeathScenario s)
	{
		if (rule.getCoins() == ItemRules.SCEPTRE_REPAIR)
		{
			return ItemRules.SCEPTRE_REPAIR_BASE + Math.max(0, s.getAncientStaffPrice());
		}
		return rule.getCoins();
	}

	private static boolean hasSceptre(List<ItemOutcome> outcomes)
	{
		for (ItemOutcome o : outcomes)
		{
			ItemRules.Rule r = ItemRules.get(o.getId());
			if (o.getFate() == Fate.BROKEN && r != null && r.getCoins() == ItemRules.SCEPTRE_REPAIR)
			{
				return true;
			}
		}
		return false;
	}

	private static String pvpContext(DeathScenario s, Location loc)
	{
		if (loc.getKind() == LocationKind.ALWAYS_PVP)
		{
			return loc.getDisplayName() + " (any death is PvP)";
		}
		if (s.getWildernessLevel() > 0)
		{
			return "Wilderness level " + s.getWildernessLevel() + ", killed by a player";
		}
		return (s.isHighRisk() ? "High-risk PvP world" : "PvP world") + ", killed by a player";
	}

	private static void addLine(List<CostLine> lines, String label, String compactLabel, long coins, boolean estimate)
	{
		if (coins > 0)
		{
			lines.add(new CostLine(label, compactLabel, coins, estimate));
		}
	}

	private static long sum(List<ItemOutcome> outcomes, Fate fate)
	{
		long sum = 0;
		for (ItemOutcome o : outcomes)
		{
			if (o.getFate() == fate)
			{
				sum += o.getCost();
			}
		}
		return sum;
	}

	/** 1234 -> "1.2k", 1500000 -> "1.5m". */
	public static String shortCoins(long coins)
	{
		if (coins >= 1_000_000_000L)
		{
			return trim(coins / 1_000_000_000.0) + "b";
		}
		if (coins >= 1_000_000)
		{
			return trim(coins / 1_000_000.0) + "m";
		}
		if (coins >= 1_000)
		{
			return trim(coins / 1_000.0) + "k";
		}
		return Long.toString(coins);
	}

	private static String trim(double v)
	{
		String s = String.format(java.util.Locale.ROOT, "%.1f", v);
		return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
	}

	private static final class Candidate
	{
		final int index;
		final DeathItem item;
		final ItemRules.Rule rule;
		final long deathValue;

		Candidate(int index, DeathItem item, ItemRules.Rule rule, long deathValue)
		{
			this.index = index;
			this.item = item;
			this.rule = rule;
			this.deathValue = deathValue;
		}
	}
}
