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

import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.RecoverySpot;
import com.deathcost.engine.Tile;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.gameval.VarbitID;

/**
 * After you die, points Shortest Path at your grave (the world map's grave marker, so the real spot even when the
 * grave lands outside an instance) or at the retrieval point. It clears the route once the grave is gone or you reach
 * the retrieval point, but only if the route is still the one it set. Call on the client thread.
 */
@Slf4j
@Singleton
class GraveGuide
{
	/** How long after a death to wait for the grave marker before using the planned spot instead. */
	private static final int MARKER_WAIT_TICKS = 15;
	/** Close enough to a retrieval point to count as there. */
	private static final int ARRIVED_DISTANCE = 4;

	@Inject
	private Client client;

	@Inject
	private ShortestPath shortestPath;

	@Inject
	private RecoveryPlanner planner;

	@Inject
	private DeathCostConfig config;

	/** The plan made just before the death, for where the items went. */
	private RecoveryPlan planAtDeath;
	private int deathTick = -1;
	/** The targets this guide set in Shortest Path; empty when it set none. */
	@Getter
	private List<Tile> guiding = Collections.emptyList();
	@Getter
	private String guidingTo;
	private boolean graveRoute;

	/** The local player died; {@code plan} is the recovery plan for where they stood. */
	void onDeath(RecoveryPlan plan)
	{
		planAtDeath = plan;
		deathTick = client.getTickCount();
	}

	void onTick()
	{
		if (!config.guideToGrave())
		{
			if (!guiding.isEmpty())
			{
				stop();
			}
			return;
		}
		if (deathTick >= 0)
		{
			startAfterDeath();
		}
		else if (!guiding.isEmpty())
		{
			checkDone();
		}
	}

	private void startAfterDeath()
	{
		int since = client.getTickCount() - deathTick;
		if (client.getLocalPlayer() == null || since < 5)
		{
			return;
		}
		Tile marker = planner.existingGrave();
		RecoverySpot spot = planAtDeath == null ? null : planAtDeath.getSpot();
		if (marker != null)
		{
			start(Collections.singletonList(marker), "your grave", true);
		}
		else if (spot != null && spot.isRetrieval() && !spot.getTiles().isEmpty())
		{
			start(spot.getTiles(), spot.getWhere(), false);
		}
		else if (since > MARKER_WAIT_TICKS)
		{
			// no grave marker: a safe death, a player-killer, or a marker the client never got
			if (spot != null && !spot.getTiles().isEmpty() && client.getVarbitValue(VarbitID.GRAVESTONE_VISIBLE) == 1)
			{
				start(spot.getTiles(), spot.getWhere(), true);
			}
			deathTick = -1;
		}
	}

	private void start(List<Tile> targets, String to, boolean grave)
	{
		deathTick = -1;
		if (!shortestPath.available())
		{
			return;
		}
		guiding = targets;
		guidingTo = to;
		graveRoute = grave;
		shortestPath.show(targets);
		log.debug("Death Cost: guiding to {} at {}", to, targets);
	}

	private void checkDone()
	{
		boolean done;
		if (graveRoute)
		{
			done = client.getVarbitValue(VarbitID.GRAVESTONE_VISIBLE) != 1;
		}
		else
		{
			Tile here = planner.here();
			done = here != null && guiding.stream().anyMatch(t -> t.distanceTo(here) <= ARRIVED_DISTANCE);
		}
		if (done)
		{
			stop();
		}
	}

	/** Clear the route, if Shortest Path still shows the one this guide set. */
	void stop()
	{
		List<Tile> mine = guiding;
		guiding = Collections.emptyList();
		guidingTo = null;
		if (mine.isEmpty())
		{
			return;
		}
		shortestPath.currentTarget(answer ->
		{
			Set<Tile> shown = ShortestPath.targetTiles(answer.get("target"));
			if (Boolean.TRUE.equals(answer.get("set")) && shown.equals(new java.util.LinkedHashSet<>(mine)))
			{
				shortestPath.clear();
			}
		});
	}

	boolean isGuiding()
	{
		return !guiding.isEmpty();
	}
}
