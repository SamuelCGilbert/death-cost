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

import lombok.Builder;
import lombok.Value;

/**
 * Where and how the player would die.
 */
@Value
@Builder(toBuilder = true)
public class DeathScenario
{
	@Builder.Default
	Location location = Location.DEFAULT;
	/** 0 outside the Wilderness. */
	int wildernessLevel;
	/** Standing in a dangerous area of a PvP world (outside a safe zone). */
	boolean pvpWorld;
	/** High-risk world: Protect Item doesn't work. */
	boolean highRisk;
	/** Killed by a player (only matters in the Wilderness or on a PvP world). */
	boolean killedByPlayer;
	boolean skulled;
	boolean protectItem;
	@Builder.Default
	AccountType accountType = AccountType.NORMAL;
	/** Kill count (or waves, delves, clears) for the location's learner discount; null when unknown. */
	Integer killCount;
	/** Tombs of Amascut with a limited-attempts ("death") invocation. */
	boolean toaDeathInvocations;
	/** Theatre of Blood Entry Mode (free retrieval). */
	boolean tobEntryMode;
	/** Ancient staff GE price, for ancient sceptre repairs. */
	long ancientStaffPrice;

	/** Whether this death follows PvP rules. */
	public boolean isPvpDeath()
	{
		if (location.getKind() == LocationKind.ALWAYS_PVP)
		{
			return true;
		}
		return killedByPlayer && (wildernessLevel > 0 || pvpWorld);
	}
}
