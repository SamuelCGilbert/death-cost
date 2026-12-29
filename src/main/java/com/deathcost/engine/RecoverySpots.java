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

import static com.deathcost.engine.RecoverySpot.Kind.GRAVE;
import static com.deathcost.engine.RecoverySpot.Kind.GRAVE_OUTSIDE;
import static com.deathcost.engine.RecoverySpot.Kind.RESPAWN_BESIDE_GRAVE;
import static com.deathcost.engine.RecoverySpot.Kind.RETRIEVAL;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Where items end up after dying at each place in {@link Places}.
 *
 * <p>Sources, read 2026-12-29:
 * <ul>
 * <li>Retrieval points: OSRS Wiki "Item Retrieval Service" (rev 15350506), each NPC or chest page's map pin.</li>
 * <li>"outside the instance" and "next to the grave" rules: the OSRS Wiki "Grave" page ("Graves appear either at the
 * spot the player died or outside the instance") and each boss page's death mechanics section.</li>
 * <li>Instance entrances: the "Evil Eye" boss teleport landings in Shortest Path (Skretzo/shortest-path, BSD-2,
 * commit ede6ea3, transports/teleportation_items.tsv), which land outside each boss's entrance.</li>
 * <li>Other boss areas: the {{LocLine}} coordinates on each boss's wiki page.</li>
 * </ul>
 * Tiles marked inexact are near the spot, which is close enough to pick teleports. After a real death the plugin
 * uses the game's own grave marker instead.
 */
public final class RecoverySpots
{
	private static final Map<Location, RecoverySpot> BY_LOCATION = new EnumMap<>(Location.class);
	private static final Map<String, RecoverySpot> BY_LABEL = new HashMap<>();

	static
	{
		// Item Retrieval Service
		at(Location.ZULRAH, RETRIEVAL, "Priestess Zul-Gwenwynig, Zul-Andra", true, 2212, 3057, 0);
		BY_LOCATION.put(Location.VORKATH, RecoverySpot.of(RETRIEVAL, "Torfinn, Rellekka docks or Ungael", true,
			Tile.of(2641, 3697, 0), Tile.of(2278, 4034, 0)));
		at(Location.ALCHEMICAL_HYDRA, RETRIEVAL, "Orrvor quo Maten, Karuulm Slayer Dungeon", true, 1348, 10243, 0);
		at(Location.GROTESQUE_GUARDIANS, RETRIEVAL, "Magical Chest, Slayer Tower roof", true, 3422, 3544, 2);
		// "a chest in the Ancient Prison's safe rooms" (Nex page); tile is the God Wars Dungeon entrance
		at(Location.NEX, RETRIEVAL, "Chest in the Ancient Prison safe room (God Wars Dungeon)", false, 2882, 5311, 2);
		BY_LOCATION.put(Location.NIGHTMARE, RecoverySpot.of(RETRIEVAL,
			"Shura (Nightmare) or Sister Senga (Phosani's), Sisterhood Sanctuary", true,
			Tile.of(3808, 9744, 0), Tile.of(3810, 9780, 0)));
		at(Location.HESPORI, RETRIEVAL, "Arno, Farming Guild", true, 1231, 3729, 0);
		at(Location.HALLOWED_SEPULCHRE, RETRIEVAL, "Mysterious Stranger, Hallowed Sepulchre lobby", true, 2400, 5986, 0);
		at(Location.THEATRE_OF_BLOOD, RETRIEVAL, "Chest north of the Ver Sinhaza bank", true, 3657, 3223, 0);
		at(Location.VOLCANIC_MINE, RETRIEVAL, "Petrified Pete, Volcanic Mine", true, 3817, 3809, 0);
		at(Location.MIMIC, RETRIEVAL, "Strange casket, Kourend Castle", true, 1646, 3570, 1);
		// the wiki names only "Chest"; the tile is the Tombs of Amascut entrance
		at(Location.TOMBS_OF_AMASCUT, RETRIEVAL, "Chest at the Tombs of Amascut entrance", false, 3345, 2725, 0);

		// Graves outside the instance (boss pages: "a grave outside the instance")
		at(Location.VARDORVIS, GRAVE_OUTSIDE, "Outside Vardorvis's arena, Stranglewood", true, 1129, 3418, 0);
		at(Location.THE_LEVIATHAN, GRAVE_OUTSIDE, "Outside the Leviathan's arena, the Scar", true, 2081, 6372, 0);
		// the wiki map pin for the whole undercity
		at(Location.THE_WHISPERER, GRAVE_OUTSIDE, "Outside the Whisperer's arena, Lassar Undercity", false,
			2663, 6367, 0);
		// "their grave will appear by the asylum gates" (Duke Sucellus/Strategies); no tile for the gates yet
		BY_LOCATION.put(Location.DUKE_SUCELLUS, RecoverySpot.of(GRAVE_OUTSIDE,
			"By the asylum gates, Ghorrock Prison", false));
		// "gravestones will be located outside the entrance"; the tile is the outer side of the entrance
		at(Location.FRACTURED_ARCHIVE, GRAVE_OUTSIDE, "Outside the Fractured Archive entrance", true, 4053, 4568, 0);
		at(Location.MAGGOT_KING, GRAVE_OUTSIDE, "Outside the Maggot King's lair", false, 2658, 7792, 0);

		// You respawn in the lobby beside the grave ("sent back to the lobby ... Their grave is also located there")
		at(Location.YAMA, RESPAWN_BESIDE_GRAVE, "The Voice of Yama, next to your grave", true, 1435, 3669, 0);
		at(Location.DOOM_OF_MOKHAIOTL, RESPAWN_BESIDE_GRAVE, "The delve lobby, next to your grave", true, 1309, 3104, 0);
		at(Location.FORTIS_COLOSSEUM, RESPAWN_BESIDE_GRAVE, "The Colosseum lobby, next to your grave", true,
			1795, 3107, 0);

		// Ordinary grave deaths (labels from Places)
		// God Wars Dungeon generals: the rooms are not instanced unless you pay for one
		label("General Graardor", GRAVE, "Bandos's room, God Wars Dungeon", true, 2872, 5358, 2);
		label("K'ril Tsutsaroth", GRAVE, "Zamorak's room, God Wars Dungeon", true, 2925, 5322, 2);
		label("Kree'arra", GRAVE, "Armadyl's room, God Wars Dungeon", true, 2832, 5302, 2);
		label("Commander Zilyana", GRAVE, "Saradomin's room, God Wars Dungeon", false, 2882, 5311, 2);
		label("Cerberus", GRAVE_OUTSIDE, "Outside Cerberus's lair, Taverley Dungeon", true, 2873, 9847, 0);
		label("Kraken", GRAVE, "Kraken Cove", false, 2278, 10034, 0);
		label("Thermonuclear smoke devil", GRAVE, "Smoke Devil Dungeon", false, 2360, 9452, 0);
		label("Abyssal Sire", GRAVE, "Abyssal Nexus", false, 3107, 4791, 0);
		label("Kalphite Queen", GRAVE, "Kalphite Lair", false, 3483, 9510, 2);
		label("Corporeal Beast", GRAVE, "Corporeal Beast's lair", false, 2964, 4382, 2);
		label("Dagannoth Kings", GRAVE, "Dagannoth Kings' lair, Waterbirth Island", false, 2899, 4450, 0);
		label("Sarachnis", GRAVE, "Sarachnis's lair, Forthos Dungeon", false, 1840, 9900, 0);
		label("Barrows", GRAVE, "Barrows", false, 3565, 3289, 0);
		label("Giant Mole", GRAVE, "Mole Hole, under Falador Park", false, 1759, 5189, 0);
		// "their grave will appear outside the lair in the Ghorrock Dungeon"
		label("Phantom Muspah", GRAVE_OUTSIDE, "Outside the Muspah's lair, Ghorrock Dungeon", true, 2912, 10336, 0);
		label("Araxxor", GRAVE_OUTSIDE, "Outside Araxxor's lair, Morytania Spider Cave", false, 3658, 9815, 0);
		label("The Hueycoatl", GRAVE, "The Darkfrost", false, 1509, 3290, 0);
		label("Scurrius", GRAVE, "Scurrius's lair, Varrock Sewers", false, 3299, 9867, 0);
		// "gravestone placed outside the entrance"
		label("The Royal Titans", GRAVE_OUTSIDE, "Outside the Royal Titans' entrance, Asgarnian Ice Dungeon", true,
			2952, 9574, 0);
		label("Amoxliatl", GRAVE_OUTSIDE, "Outside Amoxliatl's lair, Ruins of Tapoyauik", false, 1693, 3232, 0);
		// Moon lobbies: next to each moon's statue, from Shortest Path's Neypotzli transports (lobby entrances and
		// statues). Its data has no way into the Eclipse Moon lobby, so that route ends in the Streambound Cavern.
		// Each falls back to the Cam Torum entrance (Shortest Path's "Moons of Peril" Evil Eye landing) when Shortest
		// Path won't route underground, e.g. when it reads the quest progress as too low.
		moon("Perilous Moons", "Neypotzli antechamber, under Cam Torum", Tile.of(1441, 9637, 1));
		moon("Blue Moon", "Blue Moon lobby, Neypotzli", Tile.of(1440, 9656, 0));
		moon("Blood Moon", "Blood Moon lobby, Neypotzli", Tile.of(1414, 9632, 0));
		moon("Eclipse Moon", "Eclipse Moon lobby, Neypotzli (route ends in the Streambound Cavern next door)",
			Tile.of(1481, 9669, 0));
		label("Skotizo", GRAVE_OUTSIDE, "Outside Skotizo's lair, Catacombs of Kourend", false, 1666, 10050, 0);
		// Obor's lair is instanced; its page gives no tile for the gate
		BY_LABEL.put("Obor", RecoverySpot.of(GRAVE_OUTSIDE, "Outside Obor's gate, Edgeville Dungeon", false));
		label("Bryophyta", GRAVE_OUTSIDE, "Outside Bryophyta's lair, Varrock Sewers", false, 3220, 9933, 0);
		label("Tormented demons", GRAVE, "Ancient Guthixian Temple", false, 4136, 4372, 0);
		label("Wintertodt", GRAVE, "Wintertodt prison", false, 1630, 3981, 0);
		label("Tempoross", GRAVE, "Tempoross Cove", false, 3148, 2840, 0);
		label("Zalcano", GRAVE, "Zalcano's lair, under Prifddinas", false, 3031, 6048, 0);
		// "In the main lair, the gravestone will be located where the player died" (King Black Dragon page)
		label("King Black Dragon", GRAVE, "King Black Dragon Lair", false, 2271, 4680, 0);
		label("Deranged Archaeologist", GRAVE, "Tar Swamp, Fossil Island", false, 3683, 3706, 0);
		label("Brutus", GRAVE_OUTSIDE, "Lumbridge cow field", false, 3263, 3297, 0);
		// "instead of the Mad Angel boss lobby as intended" (bug note on the Mad Angel page)
		label("Mad Angel", GRAVE_OUTSIDE, "Mad Angel boss lobby, Ardeaglais", false, 2532, 2215, 0);
		label("Shellbane Gryphon", GRAVE_OUTSIDE, "Outside the gryphon's cave, the Great Conch", true, 3176, 2477, 0);

		// Wilderness bosses: if the boss kills you, the grave is where you die (Grave: "upon a PvM death in the
		// Wilderness")
		label("Artio", GRAVE, "Hunter's End, Wilderness 21", false, 3115, 3675, 0);
		label("Calvar'ion", GRAVE, "Skeletal Tomb, Wilderness 21", false, 3180, 3682, 0);
		label("Crazy Archaeologist", GRAVE, "Ruins, Wilderness 23", false, 2977, 3702, 0);
		label("Spindel", GRAVE, "Web Chasm, Wilderness 29", false, 3182, 3744, 0);
		label("Venenatis", GRAVE, "Silk Chasm, Wilderness 35", false, 3319, 3798, 0);
		label("Vet'ion", GRAVE, "Vet'ion's Rest, Wilderness 35", false, 3219, 3788, 0);
		label("Callisto", GRAVE, "Callisto's Den, Wilderness 40", false, 3291, 3849, 0);
		label("Chaos Fanatic", GRAVE, "West of the Lava Maze, Wilderness 42", false, 2979, 3846, 0);
		label("Chaos Elemental", GRAVE, "West of the Rogues' Castle, deep Wilderness", false, 3261, 3927, 0);
		label("Scorpia", GRAVE, "Scorpion Pit, Wilderness 53", false, 3232, 3950, 0);
	}

	private RecoverySpots()
	{
	}

	/** The spot for a searched place, or null when it isn't known (then the route can't be planned). */
	public static RecoverySpot forTarget(Places.Target target)
	{
		RecoverySpot byLabel = BY_LABEL.get(target.getLabel());
		return byLabel != null ? byLabel : BY_LOCATION.get(target.getLocation());
	}

	/** The spot for a special place, or null for ordinary graves (the grave is where you die). */
	public static RecoverySpot forLocation(Location location)
	{
		return BY_LOCATION.get(location);
	}

	/** A known spot within 80 tiles of {@code here} that has an outside fallback, or null. */
	static RecoverySpot nearestWithFallback(Tile here)
	{
		RecoverySpot best = null;
		int bestDistance = 81;
		for (RecoverySpot s : BY_LABEL.values())
		{
			if (s.getFallbackTiles().isEmpty())
			{
				continue;
			}
			for (Tile t : s.getTiles())
			{
				int d = Math.max(Math.abs(t.getX() - here.getX()), Math.abs(t.getY() - here.getY()));
				if (d < bestDistance)
				{
					bestDistance = d;
					best = s;
				}
			}
		}
		return best;
	}

	static Map<String, RecoverySpot> labels()
	{
		return BY_LABEL;
	}

	private static void moon(String label, String where, Tile tile)
	{
		BY_LABEL.put(label, RecoverySpot.of(GRAVE, where, false, tile)
			.withFallback("the Cam Torum entrance", Tile.of(1436, 3128, 0)));
	}

	private static void at(Location l, RecoverySpot.Kind kind, String where, boolean exact, int x, int y, int plane)
	{
		BY_LOCATION.put(l, RecoverySpot.of(kind, where, exact, Tile.of(x, y, plane)));
	}

	private static void label(String label, RecoverySpot.Kind kind, String where, boolean exact, int x, int y,
		int plane)
	{
		BY_LABEL.put(label, RecoverySpot.of(kind, where, exact, Tile.of(x, y, plane)));
	}
}
