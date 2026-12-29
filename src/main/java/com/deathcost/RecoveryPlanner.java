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
package com.deathcost;

import com.deathcost.engine.DeathEstimate;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.Places;
import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.RecoveryPlans;
import com.deathcost.engine.Respawn;
import com.deathcost.engine.Tile;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;

/**
 * Builds the recovery plan for the panel: where the items end up ({@link RecoveryPlans}), where you respawn, and
 * Shortest Path's route between the two. A route is only asked for again when the spot, the respawn point or what you
 * carry changes. Call on the client thread.
 */
@Slf4j
@Singleton
class RecoveryPlanner
{
	/** Re-ask at most this often, in ticks, while carried items keep changing. */
	private static final int MIN_TICKS_BETWEEN_QUERIES = 5;

	@Inject
	private Client client;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ShortestPath shortestPath;

	/** Base names of the items in your bank when it was last open; null until then. */
	private volatile Set<String> bankNames;

	private Key lastKey;
	private RecoveryPlan lastPlan;
	private int lastQueryTick = -100;
	/** Called (on the client thread) when a route answer arrives, so the panel can redraw. */
	private Runnable onUpdate = () -> { };

	void setOnUpdate(Runnable onUpdate)
	{
		this.onUpdate = onUpdate;
	}

	void setBankNames(Set<String> names)
	{
		bankNames = names;
	}

	void reset()
	{
		lastKey = null;
		lastPlan = null;
		shortestPath.cancelQueries();
	}

	/** The plan for dying as {@code set} describes, at {@code target} (null = here). */
	RecoveryPlan plan(EstimateSet set, Places.Target target, int carriedHash)
	{
		// In PvP areas a grave only appears if a monster kills you; plan for that case
		DeathEstimate estimate = set.getKilledByMonster() != null ? set.getKilledByMonster() : set.getMain();
		DeathScenario scenario = set.getKilledByMonster() != null
			? set.getScenario().toBuilder().killedByPlayer(false).build() : set.getScenario();
		RecoveryPlan base = RecoveryPlans.spot(estimate, scenario, target, here(), inInstance(), existingGrave());
		if (base.getStatus() != RecoveryPlan.Status.ASKING)
		{
			lastKey = null;
			return withRespawn(base);
		}
		if (!shortestPath.available())
		{
			lastKey = null;
			return withRespawn(base.toBuilder().status(RecoveryPlan.Status.NO_SHORTEST_PATH)
				.reason("Install or turn on the Shortest Path plugin to see the route.").build());
		}
		RespawnGuess respawn = respawn();
		Key key = new Key(base.getSpot().getTiles(), respawn.point, carriedHash);
		List<com.deathcost.engine.ItemOutcome> outcomes = estimate.getItems();
		if (key.equals(lastKey) && lastPlan != null)
		{
			return marked(lastPlan, outcomes);
		}
		boolean onlyItemsChanged = lastKey != null && lastKey.withoutItems().equals(key.withoutItems());
		int tick = client.getTickCount();
		if (onlyItemsChanged && tick - lastQueryTick < MIN_TICKS_BETWEEN_QUERIES && lastPlan != null)
		{
			return marked(lastPlan, outcomes);
		}
		lastKey = key;
		lastQueryTick = tick;
		RecoveryPlan asking = base.toBuilder().respawn(respawn.point).respawnAssumed(respawn.assumed).build();
		// keep showing the old route while a new one is worked out for the same spot
		lastPlan = onlyItemsChanged && lastPlan != null ? lastPlan : asking;
		shortestPath.cancelQueries();
		shortestPath.query(respawn.point.getTile(), base.getSpot().getTiles(), result ->
		{
			if (!key.equals(lastKey))
			{
				return;
			}
			lastPlan = fromResult(asking, result);
			if (lastPlan.getStatus() == RecoveryPlan.Status.ROUTE)
			{
				onUpdate.run();
				return;
			}
			log.debug("Death Cost: no route to {}: {}", asking.getSpot().getTiles(), result);
			List<Tile> fallback = asking.getSpot().getFallbackTiles();
			if (!fallback.isEmpty())
			{
				// route to the outside entrance instead, so there's still a way most of the way back
				shortestPath.query(respawn.point.getTile(), fallback, outside ->
				{
					if (key.equals(lastKey))
					{
						lastPlan = fallbackPlan(lastPlan, outside);
						onUpdate.run();
					}
				});
			}
			onUpdate.run();
		});
		return marked(lastPlan, outcomes);
	}

	/** Within this many tiles of the spot counts as getting there. */
	static final int CLOSE_ENOUGH = 12;

	static RecoveryPlan fromResult(RecoveryPlan asking, Map<String, Object> result)
	{
		boolean reached = Boolean.TRUE.equals(result.get("reached"));
		List<RecoveryPlan.Step> steps = ShortestPath.steps(result.get("transports"));
		if (Boolean.TRUE.equals(result.get("bankVisited")))
		{
			steps.add(0, new RecoveryPlan.Step(RecoveryPlan.StepKind.BANK, "Bank first"));
		}
		Object cost = result.get("cost");
		int shortBy = reached ? 0 : tilesShort(result.get("closest"), asking.getSpot().getTiles());
		RecoveryPlan.RecoveryPlanBuilder b = asking.toBuilder()
			.steps(steps)
			.ticks(cost instanceof Integer && (Integer) cost >= 0 ? (Integer) cost : -1)
			.tilesShort(shortBy);
		if (reached || shortBy <= CLOSE_ENOUGH)
		{
			return b.status(RecoveryPlan.Status.ROUTE).build();
		}
		return b.status(RecoveryPlan.Status.NO_ROUTE).reason(noRouteReason(result.get("reason"))).build();
	}

	/** The route to the spot's outside fallback, when Shortest Path won't go all the way. */
	static RecoveryPlan fallbackPlan(RecoveryPlan failed, Map<String, Object> result)
	{
		if (!Boolean.TRUE.equals(result.get("reached")))
		{
			return failed;
		}
		List<RecoveryPlan.Step> steps = ShortestPath.steps(result.get("transports"));
		if (Boolean.TRUE.equals(result.get("bankVisited")))
		{
			steps.add(0, new RecoveryPlan.Step(RecoveryPlan.StepKind.BANK, "Bank first"));
		}
		Object cost = result.get("cost");
		return failed.toBuilder()
			.status(RecoveryPlan.Status.NO_ROUTE)
			.steps(steps)
			.ticks(cost instanceof Integer && (Integer) cost >= 0 ? (Integer) cost : -1)
			.reason("This gets you to " + failed.getSpot().getFallbackWhere() + ". Shortest Path won't route "
				+ "further, often because it reads your quest progress as too low. Walk the rest.")
			.build();
	}

	/** Shortest Path's termination reason in plain words. */
	static String noRouteReason(Object reason)
	{
		String r = reason == null ? "" : reason.toString();
		switch (r)
		{
			case "SEARCH_EXHAUSTED":
				return "Shortest Path knows no way in with your unlocks and teleport settings.";
			case "CUTOFF_REACHED":
				return "Shortest Path gave up before finding the way (the trip is too long or complex for it).";
			case "CANCELLED":
			case "SHUTDOWN":
				return "The route search was stopped. It retries when something changes.";
			default:
				return "Shortest Path found no full route" + (r.isEmpty() ? "." : " (" + r + ").");
		}
	}

	/** Tiles between where the route ends and the nearest spot tile; MAX_VALUE when unknown. */
	static int tilesShort(Object closest, List<Tile> targets)
	{
		if (!(closest instanceof net.runelite.api.coords.WorldPoint))
		{
			return Integer.MAX_VALUE;
		}
		net.runelite.api.coords.WorldPoint c = (net.runelite.api.coords.WorldPoint) closest;
		Tile end = Tile.of(c.getX(), c.getY(), c.getPlane());
		int best = Integer.MAX_VALUE;
		for (Tile t : targets)
		{
			best = Math.min(best, t.distanceTo(end));
		}
		return best;
	}

	/** Mark the steps that use items you'd lose, against your bank as last seen. */
	private RecoveryPlan marked(RecoveryPlan plan, List<com.deathcost.engine.ItemOutcome> outcomes)
	{
		if (plan == null || plan.getSteps().isEmpty())
		{
			return plan;
		}
		return plan.toBuilder().steps(RecoveryPlans.markLostItems(plan.getSteps(), outcomes, bankNames)).build();
	}

	private RecoveryPlan withRespawn(RecoveryPlan plan)
	{
		if (plan.getStatus() == RecoveryPlan.Status.NOTHING_TO_RECOVER
			|| plan.getStatus() == RecoveryPlan.Status.BESIDE_GRAVE)
		{
			return plan;
		}
		RespawnGuess r = respawn();
		return plan.toBuilder().respawn(r.point).respawnAssumed(r.assumed).build();
	}

	/**
	 * The respawn point: five points have a varbit (Shortest Path's respawn-signals.tsv); otherwise Shortest Path's
	 * per-account setting, which it keeps in step with the NPC dialogue that sets Lumbridge, Prifddinas or Ferox.
	 */
	RespawnGuess respawn()
	{
		for (Respawn r : Respawn.values())
		{
			if (r.getVarbit() > 0 && client.getVarbitValue(r.getVarbit()) == 1)
			{
				return new RespawnGuess(r, false);
			}
		}
		Respawn saved = Respawn.fromName(configManager.getRSProfileConfiguration(ShortestPath.NAMESPACE,
			"respawnPoint"));
		if (saved != null)
		{
			return new RespawnGuess(saved, false);
		}
		return new RespawnGuess(Respawn.LUMBRIDGE, true);
	}

	/** The grave that's still up, from the world map's grave marker (varc worldmap_gravestone). */
	Tile existingGrave()
	{
		if (client.getVarbitValue(VarbitID.GRAVESTONE_VISIBLE) != 1)
		{
			return null;
		}
		return Tile.unpack(client.getVarcIntValue(VarClientID.WORLDMAP_GRAVESTONE));
	}

	/** Your tile on the real map (inside an instance, the tile it copies). */
	Tile here()
	{
		Player me = client.getLocalPlayer();
		if (me == null)
		{
			return null;
		}
		WorldPoint wp = WorldPoint.fromLocalInstance(client, me.getLocalLocation());
		return wp == null ? null : Tile.of(wp.getX(), wp.getY(), wp.getPlane());
	}

	boolean inInstance()
	{
		WorldView view = client.getTopLevelWorldView();
		return view != null && view.isInstance();
	}

	@Value
	static class RespawnGuess
	{
		Respawn point;
		boolean assumed;
	}

	@Value
	private static class Key
	{
		List<Tile> targets;
		Respawn respawn;
		int carried;

		Key withoutItems()
		{
			return new Key(targets, respawn, 0);
		}
	}
}
