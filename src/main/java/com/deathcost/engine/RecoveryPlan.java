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

import java.util.Collections;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/** How to get back to your items after a death: where they are, where you respawn, and the route. */
@Value
@Builder(toBuilder = true)
public class RecoveryPlan
{
	public enum Status
	{
		/** Safe death, or a player-killer gets everything: nothing to pick up. */
		NOTHING_TO_RECOVER,
		/** You respawn next to your grave. */
		BESIDE_GRAVE,
		/** We don't know where the items end up, so there's no route. */
		NO_SPOT,
		/** Waiting for Shortest Path's answer. */
		ASKING,
		/** Shortest Path isn't installed or is turned off. */
		NO_SHORTEST_PATH,
		/** A route was found. */
		ROUTE,
		/** Shortest Path found no route (missing unlocks or teleports). */
		NO_ROUTE
	}

	public enum StepKind
	{
		BANK,
		/** A teleport, spell, fairy ring, boat or other named transport. */
		TRAVEL,
		/** A door, ladder or shortcut on the way. */
		OBSTACLE
	}

	@Value
	public static class Step
	{
		StepKind kind;
		String text;
		/** The item this step uses that you'd lose in the death (it goes to the grave), or null. */
		String lostItem;
		/** For a lost item: whether your bank (as last seen) has another; null when the bank wasn't seen. */
		Boolean spareInBank;

		public Step(StepKind kind, String text)
		{
			this(kind, text, null, null);
		}

		public Step(StepKind kind, String text, String lostItem, Boolean spareInBank)
		{
			this.kind = kind;
			this.text = text;
			this.lostItem = lostItem;
			this.spareInBank = spareInBank;
		}
	}

	Status status;
	/** Why there's nothing to do, or what's missing, in one line. */
	String reason;
	/** The spot, or null for NOTHING_TO_RECOVER. */
	RecoverySpot spot;
	/** Where you respawn; null when you respawn beside the grave or there's nothing to recover. */
	Respawn respawn;
	/** True when the respawn point is a guess (Lumbridge with no setting found). */
	boolean respawnAssumed;
	@Builder.Default
	List<Step> steps = Collections.emptyList();
	/** Shortest Path's route cost in game ticks; -1 when unknown. */
	@Builder.Default
	int ticks = -1;
	/**
	 * How far from the spot the route ends, in tiles: 0 when it gets there. Shortest Path stops short when the spot
	 * itself is blocked on its map or needs an unlock it doesn't know about.
	 */
	@Builder.Default
	int tilesShort = 0;
	/** Other warnings. Steps that use an item you'd lose are marked on the step itself. */
	@Builder.Default
	List<String> notes = Collections.emptyList();

	/** Rough minutes for the route (a tick is 0.6 s). */
	public int minutes()
	{
		return ticks < 0 ? -1 : Math.max(1, (int) Math.round(ticks * 0.6 / 60));
	}
}
