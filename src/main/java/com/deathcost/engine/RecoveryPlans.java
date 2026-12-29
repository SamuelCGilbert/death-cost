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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Decides where a death's items end up, before any route is asked for. */
public final class RecoveryPlans
{
	private RecoveryPlans()
	{
	}

	/**
	 * The plan before routing: NOTHING_TO_RECOVER, BESIDE_GRAVE or NO_SPOT are final; otherwise the spot to route to
	 * (status ASKING).
	 *
	 * @param estimate      the estimate the plan is for (in PvP areas, the "a monster kills you" one)
	 * @param target        the searched place, or null for where you stand
	 * @param here          the real tile you stand on (instances mapped back to the real map), or null
	 * @param inInstance    whether you stand in an instance
	 * @param existingGrave the tile of a grave that's still up, or null
	 */
	public static RecoveryPlan spot(DeathEstimate estimate, DeathScenario scenario, Places.Target target, Tile here,
		boolean inInstance, Tile existingGrave)
	{
		RecoveryPlan.RecoveryPlanBuilder plan = RecoveryPlan.builder();
		if (estimate.getKind() == LocationKind.SAFE)
		{
			return plan.status(RecoveryPlan.Status.NOTHING_TO_RECOVER).reason("Safe death: you keep everything.").build();
		}
		if (estimate.isPvp() && scenario.isKilledByPlayer())
		{
			return plan.status(RecoveryPlan.Status.NOTHING_TO_RECOVER)
				.reason("A player-killer takes the items, so there's nothing to go back for.").build();
		}
		if (estimate.getKind() == LocationKind.RETRIEVAL || estimate.getKind() == LocationKind.RETRIEVAL_TIERED)
		{
			RecoverySpot s = RecoverySpots.forLocation(scenario.getLocation());
			return s == null ? unknown(plan, "The retrieval point for this place isn't in the plugin yet.")
				: route(plan, s);
		}
		if (estimate.getKind() == LocationKind.ALWAYS_PVP)
		{
			return plan.status(RecoveryPlan.Status.NOTHING_TO_RECOVER)
				.reason("Items are lost here, so there's nothing to go back for.").build();
		}
		// A new death adds to a grave that's still up, except in the Wilderness ("Grave", OSRS Wiki)
		if (existingGrave != null && scenario.getWildernessLevel() == 0)
		{
			return route(plan, RecoverySpot.graveAt(existingGrave, "Your grave that's still up (new items join it)",
				true));
		}
		RecoverySpot s = target != null ? RecoverySpots.forTarget(target) : RecoverySpots.forLocation(scenario.getLocation());
		if (s == null && target != null)
		{
			return unknown(plan, "The grave appears where you die. Pick a boss to plan a route.");
		}
		if (s == null)
		{
			if (here == null)
			{
				return unknown(plan, "Your position isn't known yet.");
			}
			s = inInstance
				? RecoverySpot.of(RecoverySpot.Kind.GRAVE_OUTSIDE, "Outside this instance, near its entrance", false, here)
				: RecoverySpot.graveAt(here, "Where you're standing", true);
			RecoverySpot near = RecoverySpots.nearestWithFallback(here);
			if (near != null)
			{
				s = s.withFallback(near.getFallbackWhere(),
					near.getFallbackTiles().toArray(new Tile[0]));
			}
		}
		if (s.getKind() == RecoverySpot.Kind.RESPAWN_BESIDE_GRAVE)
		{
			return plan.status(RecoveryPlan.Status.BESIDE_GRAVE).spot(s)
				.reason("You respawn next to your grave, so there's no trip back.").build();
		}
		return route(plan, s);
	}

	private static RecoveryPlan route(RecoveryPlan.RecoveryPlanBuilder plan, RecoverySpot s)
	{
		if (s.getTiles().isEmpty())
		{
			return plan.status(RecoveryPlan.Status.NO_SPOT).spot(s)
				.reason("The exact spot isn't in the plugin yet, so there's no route.").build();
		}
		return plan.status(RecoveryPlan.Status.ASKING).spot(s).build();
	}

	private static RecoveryPlan unknown(RecoveryPlan.RecoveryPlanBuilder plan, String reason)
	{
		return plan.status(RecoveryPlan.Status.NO_SPOT).reason(reason).build();
	}

	/**
	 * Marks the steps that use an item you'd lose. Shortest Path planned with what you carry now, but after the death
	 * only kept items are on you. Item teleports read "Item: destination" ("Ring of dueling: Castle Wars"); spells
	 * have no colon ("Varrock Teleport"), so only text before a colon is matched against item names.
	 *
	 * @param bankNames base names of the items in your bank as last seen, or null when it wasn't seen
	 */
	public static List<RecoveryPlan.Step> markLostItems(List<RecoveryPlan.Step> steps, List<ItemOutcome> outcomes,
		Set<String> bankNames)
	{
		Map<String, String> lost = new LinkedHashMap<>();
		Set<String> kept = new LinkedHashSet<>();
		for (ItemOutcome o : outcomes)
		{
			String n = baseName(o.getName());
			if (o.getFate() == Fate.KEPT || o.getFate() == Fate.ALWAYS_KEPT)
			{
				kept.add(n);
			}
			else if (!n.isEmpty())
			{
				lost.putIfAbsent(n, displayName(o.getName()));
			}
		}
		List<RecoveryPlan.Step> out = new ArrayList<>(steps.size());
		for (RecoveryPlan.Step step : steps)
		{
			String hit = null;
			int colon = step.getText().indexOf(':');
			if (step.getKind() == RecoveryPlan.StepKind.TRAVEL && colon > 0)
			{
				String via = baseName(step.getText().substring(0, colon));
				for (Map.Entry<String, String> e : lost.entrySet())
				{
					if (!kept.contains(e.getKey()) && sameItem(e.getKey(), via))
					{
						hit = e.getKey();
						break;
					}
				}
			}
			if (hit == null)
			{
				out.add(step);
			}
			else
			{
				Boolean spare = bankNames == null ? null : bankNames.contains(hit);
				out.add(new RecoveryPlan.Step(step.getKind(), step.getText(), lost.get(hit), spare));
			}
		}
		return out;
	}

	/**
	 * Whether Shortest Path's name for a teleport item ({@code via}) is the item {@code item} (both base names). Game
	 * names can be shortened or numbered where Shortest Path's aren't: "construct. cape" is "construction cape",
	 * "ardougne cloak 4" is "ardougne cloak". Each item word must start its word in {@code via}.
	 */
	static boolean sameItem(String item, String via)
	{
		String[] iw = words(item.replaceAll("(\\s+\\d+)+$", ""));
		String[] vw = words(via);
		if (iw.length == 0 || vw.length < iw.length)
		{
			return false;
		}
		for (int i = 0; i < iw.length; i++)
		{
			if (!vw[i].startsWith(iw[i]))
			{
				return false;
			}
		}
		return true;
	}

	private static String[] words(String s)
	{
		String t = s.replaceAll("[^a-z0-9' ]", " ").trim();
		return t.isEmpty() ? new String[0] : t.split("\\s+");
	}

	/** "Construction cape(t)" -> "Construction cape". */
	static String displayName(String name)
	{
		return name == null ? "" : name.replaceAll("\\s*\\([^)]*\\)", "").trim();
	}

	/** Lower case, without charges, doses or "(t)": "Ring of dueling(8)" -> "ring of dueling". */
	public static String baseName(String name)
	{
		return displayName(name).toLowerCase(Locale.ROOT);
	}
}
