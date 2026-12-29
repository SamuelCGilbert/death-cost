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

import lombok.Value;

/** A game tile. Kept free of RuneLite types so the engine stays pure. */
@Value
public class Tile
{
	int x;
	int y;
	int plane;

	public static Tile of(int x, int y, int plane)
	{
		return new Tile(x, y, plane);
	}

	/** The game's packed coord, as clientscripts and varps hold it: plane << 28 | x << 14 | y. */
	public static Tile unpack(int coord)
	{
		if (coord <= 0)
		{
			return null;
		}
		return new Tile((coord >> 14) & 0x3FFF, coord & 0x3FFF, (coord >> 28) & 0x3);
	}

	public int pack()
	{
		return plane << 28 | x << 14 | y;
	}

	public int distanceTo(Tile o)
	{
		return o.plane != plane ? Integer.MAX_VALUE : Math.max(Math.abs(o.x - x), Math.abs(o.y - y));
	}
}
