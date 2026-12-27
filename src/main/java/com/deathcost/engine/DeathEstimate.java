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

import java.util.List;
import lombok.Value;

/**
 * The real cost of dying in one scenario.
 */
@Value
public class DeathEstimate
{
	/** Short description, e.g. "Vorkath (retrieval 100k)". */
	String context;
	LocationKind kind;
	boolean pvp;
	/** Coins actually gone after the death, if the player reclaims as cheaply as possible. */
	long totalCost;
	/** The lines that add up to {@link #totalCost}. */
	List<CostLine> breakdown;
	/** Other outcomes worth knowing (e.g. Death's Office instead of the grave); not part of the total. */
	List<CostLine> alternatives;
	List<ItemOutcome> items;
	/** Value of everything not kept. */
	long riskedValue;
	int keptSlots;
	/** True when any part of the total is an estimate. */
	boolean estimate;
	List<String> notes;
	/** Items with unusual rules (always kept, deleted, broken, untradeable...) and how to get them back. */
	List<SpecialCase> specialCases;
}
