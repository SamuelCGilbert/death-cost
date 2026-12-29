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

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Where the player respawns after a death. The tiles are the respawn spots Shortest Path (Skretzo/shortest-path,
 * BSD-2, commit ede6ea3, transports/teleportation_portals_poh.tsv) uses for each point. Five points have a varbit
 * that reads 1 while the point is chosen (shortest-path respawn-signals.tsv); Lumbridge, Prifddinas and the Ferox
 * Enclave have none, so the plugin falls back to Shortest Path's saved setting or says it assumed Lumbridge.
 */
@Getter
@RequiredArgsConstructor
public enum Respawn
{
	LUMBRIDGE("Lumbridge", Tile.of(3221, 3218, 0), -1),
	FALADOR("Falador", Tile.of(2971, 3338, 0), 668),
	CAMELOT("Camelot", Tile.of(2757, 3479, 0), 3910),
	EDGEVILLE("Edgeville", Tile.of(3095, 3469, 0), 621),
	PRIFDDINAS("Prifddinas", Tile.of(3265, 6077, 0), -1),
	FEROX_ENCLAVE("Ferox Enclave", Tile.of(3151, 3636, 0), -1),
	KOUREND_CASTLE("Kourend Castle", Tile.of(1630, 3674, 0), 12310),
	CIVITAS_ILLA_FORTIS("Civitas illa Fortis", Tile.of(1682, 3135, 0), 9805);

	private final String displayName;
	private final Tile tile;
	/** Reads 1 while this is the respawn point; -1 when the game has no such varbit. */
	private final int varbit;

	/** Shortest Path's saved name for a point ("PRIFDDINAS"), or null. */
	public static Respawn fromName(String name)
	{
		if (name == null)
		{
			return null;
		}
		for (Respawn r : values())
		{
			if (r.name().equalsIgnoreCase(name.trim()) || r.displayName.equalsIgnoreCase(name.trim()))
			{
				return r;
			}
		}
		return null;
	}
}
