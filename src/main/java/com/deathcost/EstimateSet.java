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

import com.deathcost.engine.DeathCostEngine;
import com.deathcost.engine.DeathEstimate;
import com.deathcost.engine.DeathItem;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.LocationKind;
import java.util.List;
import lombok.Value;

/**
 * The estimates shown for one situation: the main one, the other Protect Item choice, and in PvP areas the
 * monster-kill case.
 */
@Value
class EstimateSet
{
	DeathScenario scenario;
	DeathEstimate main;
	/** Same death with Protect Item switched the other way; null when it can't change anything. */
	DeathEstimate otherProtectItem;
	/** In PvP areas the main estimate is a player kill; this is the same spot if a monster kills you. */
	DeathEstimate killedByMonster;

	/**
	 * In the Wilderness or a PvP area the main estimate assumes a player kills you (the costly case), unless the
	 * caller already said who the killer is.
	 */
	static EstimateSet compute(List<DeathItem> items, DeathScenario base, Boolean killedByPlayer)
	{
		boolean pvpArea = base.getWildernessLevel() > 0 || base.isPvpWorld();
		DeathScenario main = base.toBuilder()
			.killedByPlayer(killedByPlayer != null ? killedByPlayer : pvpArea)
			.build();
		DeathEstimate mainEst = DeathCostEngine.estimate(items, main);

		DeathEstimate other = null;
		// Protect Item changes nothing for UIM, on high-risk worlds, or on safe deaths
		if (!base.getAccountType().isUltimate() && !main.isHighRisk() && mainEst.getKind() != LocationKind.SAFE)
		{
			other = DeathCostEngine.estimate(items, main.toBuilder().protectItem(!main.isProtectItem()).build());
		}

		DeathEstimate monster = null;
		if (main.isPvpDeath() && main.isKilledByPlayer())
		{
			DeathScenario m = main.toBuilder().killedByPlayer(false).build();
			if (!m.isPvpDeath())
			{
				monster = DeathCostEngine.estimate(items, m);
			}
		}
		return new EstimateSet(main, mainEst, other, monster);
	}
}
