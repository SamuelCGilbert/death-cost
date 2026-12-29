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
import java.util.HashMap;
import java.util.Map;

/**
 * Places with special death rules, and the map regions that identify them.
 *
 * <p>Fees and safe/unsafe status: OSRS Wiki pages "Item Retrieval Service", "Death/Item Recovery Fees", "Minigames"
 * and each boss's "Death mechanics" section ({{Safe death}} template), all read 2026-12-27.
 * Region IDs: RuneLite's DiscordGameEventType (BSD-2), read 2026-12-27; Revenant Caves worked out from wiki
 * coordinates. Inside instances the region is the template region ({@code WorldPoint.fromLocalInstance}).
 */
public enum Location
{
	/** Anywhere without special rules: a normal grave death. */
	DEFAULT("Grave (standard death)", LocationKind.GRAVE, 0, null, "Grave"),

	// Safe deaths
	INFERNO("Inferno", LocationKind.SAFE, 0, null, "Inferno", 9043),
	FIGHT_CAVE("TzHaar Fight Cave", LocationKind.SAFE, 0, null, "TzHaar Fight Cave", 9551),
	FIGHT_PIT("TzHaar Fight Pit", LocationKind.SAFE, 0, null, "Minigames", 9552),
	CHAMBERS_OF_XERIC("Chambers of Xeric", LocationKind.SAFE, 0, null, "Chambers of Xeric",
		12889, 13136, 13137, 13138, 13139, 13140, 13141, 13145, 13393, 13394, 13395, 13396, 13397, 13401),
	NIGHTMARE_ZONE("Nightmare Zone", LocationKind.SAFE, 0, null, "Nightmare Zone", 9033),
	PEST_CONTROL("Pest Control", LocationKind.SAFE, 0, null, "Pest Control", 10536),
	MAGE_TRAINING_ARENA("Mage Training Arena", LocationKind.SAFE, 0, null, "Mage Training Arena", 13462, 13463),
	BARBARIAN_ASSAULT("Barbarian Assault", LocationKind.SAFE, 0, null, "Minigames", 7508, 7509),
	CASTLE_WARS("Castle Wars", LocationKind.SAFE, 0, null, "Minigames", 9520, 9620),
	EMIRS_ARENA("Emir's Arena", LocationKind.SAFE, 0, null, "Minigames", 13362, 13363),
	LAST_MAN_STANDING("Last Man Standing", LocationKind.SAFE, 0, null, "Minigames",
		13658, 13659, 13660, 13914, 13915, 13916, 13918, 13919, 13920, 14174, 14175, 14176, 14430, 14431, 14432),
	SOUL_WARS("Soul Wars", LocationKind.SAFE, 0, null, "Minigames", 8493, 8748, 8749, 9005),
	TROUBLE_BREWING("Trouble Brewing", LocationKind.SAFE, 0, null, "Minigames", 15150),
	GAUNTLET("The Gauntlet", LocationKind.SAFE, 0, null, "The Gauntlet", 7512, 7768),

	// Item Retrieval Services (flat fees from the wiki table)
	ZULRAH("Zulrah", LocationKind.RETRIEVAL, 100_000, null, "Item Retrieval Service", 9007, 9008),
	VORKATH("Vorkath", LocationKind.RETRIEVAL, 100_000, null, "Item Retrieval Service", 9023),
	ALCHEMICAL_HYDRA("Alchemical Hydra", LocationKind.RETRIEVAL, 100_000, null, "Item Retrieval Service", 5536),
	GROTESQUE_GUARDIANS("Grotesque Guardians", LocationKind.RETRIEVAL, 50_000, null, "Item Retrieval Service", 6727),
	NEX("Nex", LocationKind.RETRIEVAL, 100_000, null, "Item Retrieval Service", 11601),
	/** The Nightmare and Phosani's Nightmare share a region and both cost 60k. */
	NIGHTMARE("The Nightmare / Phosani's Nightmare", LocationKind.RETRIEVAL, 60_000, null, "Item Retrieval Service", 15515),
	HESPORI("Hespori", LocationKind.RETRIEVAL, 25_000, null, "Item Retrieval Service", 5021),
	HALLOWED_SEPULCHRE("Hallowed Sepulchre", LocationKind.RETRIEVAL, 25_000, null, "Item Retrieval Service",
		8797, 9051, 9052, 9053, 9054, 9309, 9563, 9565, 9821, 10074, 10075, 10077),
	THEATRE_OF_BLOOD("Theatre of Blood", LocationKind.RETRIEVAL, 100_000, null, "Item Retrieval Service",
		12611, 12612, 12613, 12867, 12869, 13122, 13123, 13125, 13379),
	/** 150 numulite, not coins. */
	VOLCANIC_MINE("Volcanic Mine", LocationKind.RETRIEVAL, 0, null, "Item Retrieval Service", 15262, 15263),
	/** No region: The Mimic is reached from a casket, so callers pick it by name. */
	MIMIC("The Mimic", LocationKind.RETRIEVAL, 90_000, null, "Item Retrieval Service"),
	TOMBS_OF_AMASCUT("Tombs of Amascut", LocationKind.RETRIEVAL_TIERED, 0, null, "Tombs of Amascut",
		14160, 14162, 14164, 14674, 14676, 15184, 15186, 15188, 15696, 15698, 15700),

	// Grave deaths with a learner discount
	// Regions and thresholds match the game's own fee script, clientscript gravestone_generic_fee_modifiers
	// (cache 2026-10-20, Joshua-F/osrs-dumps), which checks the death tile and these kill counts.
	VARDORVIS("Vardorvis", LocationKind.GRAVE, 0, Discount.kills(5), "Vardorvis", 4405),
	DUKE_SUCELLUS("Duke Sucellus", LocationKind.GRAVE, 0, Discount.kills(5), "Duke Sucellus", 12132),
	THE_WHISPERER("The Whisperer", LocationKind.GRAVE, 0, Discount.kills(5), "The Whisperer", 10595, 9571),
	THE_LEVIATHAN("The Leviathan", LocationKind.GRAVE, 0, Discount.kills(5), "The Leviathan", 8291),
	YAMA("Yama", LocationKind.GRAVE, 0, Discount.kills(10), "Yama", 5789, 6045),
	FORTIS_COLOSSEUM("Fortis Colosseum", LocationKind.GRAVE, 0, new Discount(75, 100, "waves cleared"), "Fortis Colosseum", 7216),
	FRACTURED_ARCHIVE("The Fractured Archive", LocationKind.GRAVE, 0, new Discount(75, 5, "clears"),
		"The Fractured Archive", 16214, 16215, 16216, 16471, 16472, 16726, 16727, 16728),
	DOOM_OF_MOKHAIOTL("Doom of Mokhaiotl", LocationKind.GRAVE, 0, new Discount(75, 20, "delve levels"), "Doom of Mokhaiotl",
		5269, 13668, 14180),
	/** The discount counts kills since the 2026 change, for every player ("Maggot King", update history). */
	MAGGOT_KING("Maggot King", LocationKind.GRAVE, 0, new Discount(75, 5, "kills since the discount started"), "Maggot King",
		11645),

	// Always PvP
	REVENANT_CAVES("Revenant Caves", LocationKind.ALWAYS_PVP, 0, null, "Revenant Caves",
		12701, 12702, 12703, 12957, 12958, 12959);

	/** Zulrah's priestess is free below this kill count ("Item Retrieval Service"). */
	public static final int ZULRAH_FREE_BELOW_KC = 50;

	private static final Map<Integer, Location> BY_REGION;

	static
	{
		Map<Integer, Location> map = new HashMap<>();
		for (Location l : values())
		{
			for (int r : l.regions)
			{
				map.put(r, l);
			}
		}
		BY_REGION = Collections.unmodifiableMap(map);
	}

	private final String displayName;
	private final LocationKind kind;
	private final long retrievalFee;
	private final Discount discount;
	private final String wikiPage;
	private final int[] regions;

	Location(String displayName, LocationKind kind, long retrievalFee, Discount discount, String wikiPage, int... regions)
	{
		this.displayName = displayName;
		this.kind = kind;
		this.retrievalFee = retrievalFee;
		this.discount = discount;
		this.wikiPage = wikiPage;
		this.regions = regions;
	}

	/** The special place for a map region, or {@link #DEFAULT}. */
	public static Location fromRegion(int regionId)
	{
		return BY_REGION.getOrDefault(regionId, DEFAULT);
	}

	/**
	 * Monsters whose name isn't the place's name. Anything not here or in {@link #fromName} is a normal grave death.
	 */
	private static final Map<Location, java.util.List<String>> ALIAS_NAMES = new java.util.EnumMap<>(Location.class);

	private static final Map<String, Location> MONSTERS;

	static
	{
		Map<String, Location> m = new HashMap<>();
		// Wave and add names as the OSRS Wiki's monster pages spell them (Loadout Lab sends these), 2026-12-29.
		alias(m, INFERNO, "TzKal-Zuk", "JalTok-Jad", "Jal-Nib", "Jal-MejRah", "Jal-Ak", "Jal-AkRek-Mej",
			"Jal-AkRek-Xil", "Jal-AkRek-Ket", "Jal-ImKot", "Jal-Xil", "Jal-Zek", "Jal-MejJak");
		alias(m, FIGHT_CAVE, "TzTok-Jad", "Tz-Kih", "Tz-Kek", "Tok-Xil", "Yt-MejKot", "Ket-Zek", "Yt-HurKot");
		alias(m, BARBARIAN_ASSAULT, "Penance Fighter", "Penance Ranger", "Penance Runner", "Penance Healer",
			"Penance Queen");
		alias(m, GROTESQUE_GUARDIANS, "Dusk", "Dawn");
		alias(m, NIGHTMARE, "The Nightmare", "Nightmare", "Phosani's Nightmare");
		alias(m, FORTIS_COLOSSEUM, "Sol Heredit");
		alias(m, THEATRE_OF_BLOOD, "The Maiden of Sugadinti", "Pestilent Bloat", "Nylocas Vasilias", "Sotetseg",
			"Xarpus", "Verzik Vitur", "Nylocas Athanatos", "Nylocas Hagios", "Nylocas Ischyros", "Nylocas Matomenos",
			"Nylocas Prinkipas", "Nylocas Toxobolos");
		alias(m, TOMBS_OF_AMASCUT, "Akkha", "Ba-Ba", "Kephri", "Zebak", "Tumeken's Warden", "Elidinis' Warden",
			"Akkha's Shadow");
		alias(m, CHAMBERS_OF_XERIC, "Great Olm", "Tekton", "Vasa Nistirio", "Vespula", "Vanguard", "Muttadile",
			"Lizardman shaman", "Skeletal Mystic", "Ice demon", "Deathly ranger", "Deathly mage");
		alias(m, GAUNTLET, "Crystalline Hunllef", "Corrupted Hunllef");
		for (String creature : new String[]{"Bat", "Bear", "Dark Beast", "Dragon", "Rat", "Scorpion", "Spider",
			"Unicorn", "Wolf"})
		{
			alias(m, GAUNTLET, "Crystalline " + creature, "Corrupted " + creature);
		}
		alias(m, ALCHEMICAL_HYDRA, "Alchemical Hydra");
		alias(m, DOOM_OF_MOKHAIOTL, "Doom", "Mokhaiotl");
		alias(m, FORTIS_COLOSSEUM, "Colosseum");
		MONSTERS = Collections.unmodifiableMap(m);
	}

	private static void alias(Map<String, Location> m, Location l, String... monsters)
	{
		for (String name : monsters)
		{
			m.put(norm(name), l);
			ALIAS_NAMES.computeIfAbsent(l, k -> new java.util.ArrayList<>()).add(name);
		}
	}

	/** The monster names that map to a place (for search). */
	public static java.util.List<String> aliasesOf(Location l)
	{
		return Collections.unmodifiableList(ALIAS_NAMES.getOrDefault(l, Collections.emptyList()));
	}

	/** Lower case, letters and digits only, no leading "the", no "(awakened)"-style suffix. */
	public static String norm(String s)
	{
		String n = s.toLowerCase(java.util.Locale.ROOT).replaceAll("\\(.*?\\)", "").replaceAll("[^a-z0-9]", "");
		return n.startsWith("the") && n.length() > 3 ? n.substring(3) : n;
	}

	/** The place a monster is fought, matching place names too; unknown monsters give {@link #DEFAULT}. */
	public static Location fromMonster(String monster)
	{
		if (monster == null)
		{
			return DEFAULT;
		}
		// The wiki tags a monster's other versions with where they're fought: "Guardian (Chambers of Xeric)",
		// "Dagannoth mother (Nightmare Zone)". A tag naming a place wins over the bare name.
		java.util.regex.Matcher tag = java.util.regex.Pattern.compile("\\(([^)]*)\\)").matcher(monster);
		while (tag.find())
		{
			Location at = byName(tag.group(1));
			if (at != DEFAULT)
			{
				return at;
			}
		}
		return byName(monster);
	}

	private static Location byName(String monster)
	{
		Location l = MONSTERS.get(norm(monster));
		if (l != null)
		{
			return l;
		}
		String want = norm(monster);
		for (Location c : values())
		{
			if (c != DEFAULT && (norm(c.name()).equals(want) || norm(c.displayName).equals(want)))
			{
				return c;
			}
		}
		return DEFAULT;
	}

	/** Case-insensitive lookup by enum name, for the PluginMessage API. Unknown names give null. */
	public static Location fromName(String name)
	{
		if (name == null)
		{
			return null;
		}
		for (Location l : values())
		{
			if (l.name().equalsIgnoreCase(name.trim()))
			{
				return l;
			}
		}
		return null;
	}

	public String getDisplayName()
	{
		return displayName;
	}

	public LocationKind getKind()
	{
		return kind;
	}

	public long getRetrievalFee()
	{
		return retrievalFee;
	}

	public Discount getDiscount()
	{
		return discount;
	}

	public String getWikiPage()
	{
		return wikiPage;
	}

	public int[] getRegions()
	{
		return regions.clone();
	}

	/**
	 * A learner discount on the grave fee ("Death/Item Recovery Fees", "Discounted deaths").
	 */
	public static final class Discount
	{
		private final int percentOff;
		private final int threshold;
		private final String unit;

		Discount(int percentOff, int threshold, String unit)
		{
			this.percentOff = percentOff;
			this.threshold = threshold;
			this.unit = unit;
		}

		static Discount kills(int threshold)
		{
			return new Discount(75, threshold, "kills");
		}

		public int getPercentOff()
		{
			return percentOff;
		}

		public int getThreshold()
		{
			return threshold;
		}

		public String getUnit()
		{
			return unit;
		}
	}
}
