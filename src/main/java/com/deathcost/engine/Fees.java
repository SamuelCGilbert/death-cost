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

/**
 * Reclaim fee formulas (OSRS Wiki, "Death/Item Recovery Fees", read 2026-12-27).
 *
 * <p>The wiki tiers "each reclaimed item" by value. It also says a stack of amulets of glory (6) worth over 100k
 * pays a Death's Office fee, which only works if a stack is valued as a whole, so a stack counts as one item here.
 * That part is inferred, so stack fees are marked as estimates.
 */
public final class Fees
{
	public static final long FREE_BELOW = 100_000;
	public static final long GRAVE_CAP = 500_000;

	private Fees()
	{
	}

	/** Grave fee for one item or stack, before the cap and discounts. */
	public static long graveTier(long value)
	{
		if (value < FREE_BELOW)
		{
			return 0;
		}
		if (value < 1_000_000)
		{
			return 1_000;
		}
		if (value < 10_000_000)
		{
			return 10_000;
		}
		return 100_000;
	}

	/** Grave fee for all the items: tiered per stack, capped at 500k, halved for ironmen. */
	public static long grave(List<ItemOutcome> reclaimed, boolean ironmanDiscount)
	{
		long sum = 0;
		for (ItemOutcome o : reclaimed)
		{
			sum += graveTier(o.getValue());
		}
		sum = Math.min(sum, GRAVE_CAP);
		return ironmanDiscount ? sum / 2 : sum;
	}

	/** Death's Office fee: 5% of each item or stack worth 100k or more (2.5% for ironmen), no cap. */
	public static long deathsOffice(List<ItemOutcome> reclaimed, boolean ironmanDiscount)
	{
		long sum = 0;
		for (ItemOutcome o : reclaimed)
		{
			if (o.getValue() >= FREE_BELOW)
			{
				sum += ironmanDiscount ? o.getValue() / 40 : o.getValue() / 20;
			}
		}
		return sum;
	}

	public static long applyPercentOff(long fee, int percentOff)
	{
		return fee * (100 - percentOff) / 100;
	}
}
