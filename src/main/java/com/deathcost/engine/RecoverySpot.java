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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lombok.Value;

/** Where a death's items end up, so a recovery route can lead there. */
@Value
public class RecoverySpot
{
	public enum Kind
	{
		/** A grave where you die. */
		GRAVE,
		/** A grave outside the instance, by its entrance. */
		GRAVE_OUTSIDE,
		/** You respawn in the lobby next to your grave (Yama, Doom of Mokhaiotl, Fortis Colosseum). */
		RESPAWN_BESIDE_GRAVE,
		/** An Item Retrieval Service NPC or chest. */
		RETRIEVAL
	}

	Kind kind;
	/** Where, in words: "Torfinn, Rellekka docks". */
	String where;
	/** Route targets; the route goes to whichever is quickest. Empty when the spot isn't known. */
	List<Tile> tiles;
	/** False when the tile is only near the real spot (the boss area or its entrance). */
	boolean exact;
	/** Where to route instead when no route reaches the spot (an outside entrance), or empty. */
	List<Tile> fallbackTiles;
	/** The fallback in words: "the Cam Torum entrance". */
	String fallbackWhere;

	static RecoverySpot of(Kind kind, String where, boolean exact, Tile... tiles)
	{
		return new RecoverySpot(kind, where, Collections.unmodifiableList(Arrays.asList(tiles)), exact,
			Collections.emptyList(), null);
	}

	public RecoverySpot withFallback(String fallbackWhere, Tile... tiles)
	{
		return new RecoverySpot(kind, where, this.tiles, exact, Collections.unmodifiableList(Arrays.asList(tiles)),
			fallbackWhere);
	}

	public static RecoverySpot graveAt(Tile tile, String where, boolean exact)
	{
		return of(Kind.GRAVE, where, exact, tile);
	}

	public boolean isRetrieval()
	{
		return kind == Kind.RETRIEVAL;
	}
}
