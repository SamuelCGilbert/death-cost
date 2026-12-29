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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Value;

/**
 * Bosses and places the side panel can simulate a death at, with fuzzy search.
 *
 * <p>Bosses not in the Item Retrieval Service table or the safe-death lists are normal grave deaths (OSRS Wiki,
 * "Item Retrieval Service", "Minigames", {{Safe death}} pages, read 2026-12-27), so they share {@link Location#DEFAULT}.
 */
public final class Places
{
	@Value
	public static class Target
	{
		/** What the panel shows, e.g. "Vorkath". */
		String label;
		Location location;
		/** Wilderness level to simulate; 0 outside the Wilderness. */
		int wildernessLevel;
		/** Other names that find this entry (lower case). */
		List<String> keywords;
	}

	private static final List<Target> ALL;

	/** Extra search words for the special places (hiscore names, modes, short names). */
	private static final Map<Location, String[]> EXTRA = new EnumMap<>(Location.class);

	static
	{
		EXTRA.put(Location.CHAMBERS_OF_XERIC, new String[]{"Chambers of Xeric: Challenge Mode", "CM", "raids 1", "olm"});
		EXTRA.put(Location.THEATRE_OF_BLOOD, new String[]{"Theatre of Blood: Hard Mode", "HMT", "raids 2", "verzik"});
		EXTRA.put(Location.TOMBS_OF_AMASCUT, new String[]{"Tombs of Amascut: Expert Mode", "raids 3", "wardens"});
		EXTRA.put(Location.GAUNTLET, new String[]{"The Corrupted Gauntlet", "CG", "hunllef"});
		EXTRA.put(Location.NIGHTMARE, new String[]{"PNM", "nm"});
		EXTRA.put(Location.INFERNO, new String[]{"zuk", "inferno cape"});
		EXTRA.put(Location.FIGHT_CAVE, new String[]{"jad", "fire cape", "fight caves"});
		EXTRA.put(Location.FORTIS_COLOSSEUM, new String[]{"quiver"});
		EXTRA.put(Location.REVENANT_CAVES, new String[]{"revenants", "revs", "Revenant maledictus"});
		EXTRA.put(Location.ALCHEMICAL_HYDRA, new String[]{"hydra"});
		EXTRA.put(Location.MIMIC, new String[]{"Mimic"});
		EXTRA.put(Location.DUKE_SUCELLUS, new String[]{"duke", "dt2"});
		EXTRA.put(Location.THE_LEVIATHAN, new String[]{"levi", "dt2"});
		EXTRA.put(Location.THE_WHISPERER, new String[]{"dt2"});
		EXTRA.put(Location.VARDORVIS, new String[]{"dt2"});

		List<Target> t = new ArrayList<>();
		for (Location l : Location.values())
		{
			if (l != Location.DEFAULT)
			{
				List<String> k = new ArrayList<>(Location.aliasesOf(l));
				Collections.addAll(k, EXTRA.getOrDefault(l, new String[0]));
				t.add(new Target(l.getDisplayName(), l, 0, keywords(k)));
			}
		}

		// Ordinary grave deaths: not on the Item Retrieval Service page, not a safe death, not in the Wilderness.
		// Checked on each boss's OSRS Wiki page, 2026-12-27 (Tempoross and Wintertodt: "unsafe"; the King Black
		// Dragon Lair "itself is not the Wilderness"; Brutus, Mad Angel, Shellbane gryphon: normal graves).
		grave(t, "General Graardor", "bandos", "gwd");
		grave(t, "Commander Zilyana", "zily", "sara", "saradomin", "gwd");
		grave(t, "K'ril Tsutsaroth", "kril", "zammy", "zamorak", "gwd");
		grave(t, "Kree'arra", "arma", "armadyl", "gwd");
		grave(t, "Cerberus", "cerb");
		grave(t, "Kraken", "cave kraken");
		grave(t, "Thermonuclear smoke devil", "thermy");
		grave(t, "Abyssal Sire", "sire");
		grave(t, "Kalphite Queen", "kq");
		grave(t, "Corporeal Beast", "corp");
		grave(t, "Dagannoth Kings", "dks", "Dagannoth Prime", "Dagannoth Rex", "Dagannoth Supreme", "prime", "rex",
			"supreme");
		grave(t, "Sarachnis");
		grave(t, "Barrows", "Barrows Chests", "Ahrim", "Dharok", "Guthan", "Karil", "Torag", "Verac");
		grave(t, "Giant Mole", "mole");
		grave(t, "Phantom Muspah", "muspah");
		grave(t, "Araxxor", "araxyte");
		grave(t, "The Hueycoatl", "huey");
		grave(t, "Scurrius", "rat");
		grave(t, "The Royal Titans", "titans", "Branda", "Eldric");
		grave(t, "Amoxliatl", "amox");
		grave(t, "Perilous Moons", "Moons of Peril", "Lunar Chests", "Neypotzli");
		grave(t, "Blue Moon", "Perilous Moons", "Moons of Peril");
		grave(t, "Blood Moon", "Perilous Moons", "Moons of Peril");
		grave(t, "Eclipse Moon", "Perilous Moons", "Moons of Peril");
		grave(t, "Skotizo");
		grave(t, "Obor");
		grave(t, "Bryophyta", "bryo");
		grave(t, "Tormented demons", "tds");
		grave(t, "Wintertodt", "wt");
		grave(t, "Tempoross");
		grave(t, "Zalcano");
		grave(t, "King Black Dragon", "kbd");
		grave(t, "Deranged Archaeologist", "deranged");
		grave(t, "Brutus", "Demonic Brutus", "cow");
		grave(t, "Mad Angel");
		grave(t, "Shellbane Gryphon", "gryphon");
		grave(t, "Slayer task (anywhere else)");

		// Generic Wilderness: only "20 or below" vs "above 20" changes the rules (listed first so "wildy" finds them)
		List<String> any = keywords("wildy", "pvp", "pk");
		t.add(new Target("Wilderness, level 20 or below (PvP)", Location.DEFAULT, ItemRules.DEEP_WILDERNESS_LEVEL, any));
		t.add(new Target("Wilderness, above level 20 (PvP)", Location.DEFAULT, ItemRules.DEEP_WILDERNESS_LEVEL + 1, any));
		// Wilderness bosses, at the level each boss page gives (2026-12-27). Every one is above level 20, which is
		// what changes the rules ("(broken)"). The Chaos Elemental page says only "deep Wilderness".
		wild(t, "Artio", 21);
		wild(t, "Calvar'ion", 21, "calvarion");
		wild(t, "Crazy Archaeologist", 23, "crazy arch");
		wild(t, "Spindel", 29);
		wild(t, "Venenatis", 35, "vene");
		wild(t, "Vet'ion", 35, "vetion");
		wild(t, "Callisto", 40);
		wild(t, "Chaos Fanatic", 42);
		wild(t, "Chaos Elemental", 50, "chaos ele");
		wild(t, "Scorpia", 53);
		ALL = Collections.unmodifiableList(t);
	}

	private static void grave(List<Target> t, String label, String... keywords)
	{
		t.add(new Target(label, Location.DEFAULT, 0, keywords(keywords)));
	}

	private static void wild(List<Target> t, String label, int level, String... keywords)
	{
		List<String> k = new ArrayList<>(Arrays.asList(keywords));
		Collections.addAll(k, "wildy", "wilderness boss");
		t.add(new Target(label, Location.DEFAULT, level, keywords(k)));
	}

	private Places()
	{
	}

	public static List<Target> all()
	{
		return ALL;
	}

	/** Best matches first; an empty query gives nothing. */
	public static List<Target> search(String query, int limit)
	{
		String q = norm(query);
		if (q.isEmpty())
		{
			return Collections.emptyList();
		}
		List<Scored> scored = new ArrayList<>();
		for (int i = 0; i < ALL.size(); i++)
		{
			Target t = ALL.get(i);
			int best = score(q, t.label);
			for (String k : t.keywords)
			{
				// a keyword hit ranks just below the same hit on the label
				best = Math.max(best, score(q, k) - 1);
			}
			if (best > 0)
			{
				scored.add(new Scored(t, best, i));
			}
		}
		scored.sort(Comparator.comparingInt((Scored s) -> -s.score).thenComparingInt(s -> s.index));
		List<Target> out = new ArrayList<>();
		for (int i = 0; i < scored.size() && i < limit; i++)
		{
			out.add(scored.get(i).target);
		}
		return out;
	}

	/**
	 * Fuzzy score, 0 = no match: whole-word prefixes beat substrings, which beat letters in order (so "vork",
	 * "hydra" and "gg" style typing all work). Typos with letters in the right order still match.
	 */
	static int score(String q, String candidate)
	{
		String c = norm(candidate);
		if (c.isEmpty())
		{
			return 0;
		}
		if (c.equals(q))
		{
			return 100;
		}
		if (c.startsWith(q))
		{
			return 90;
		}
		// every query word starts a word of the candidate
		String[] words = c.split(" ");
		boolean allPrefix = true;
		for (String qw : q.split(" "))
		{
			boolean hit = false;
			for (String w : words)
			{
				hit |= w.startsWith(qw);
			}
			allPrefix &= hit;
		}
		if (allPrefix)
		{
			return 80;
		}
		String cs = c.replace(" ", "");
		String qs = q.replace(" ", "");
		if (cs.contains(qs))
		{
			return 60;
		}
		// initials ("gg" -> Grotesque Guardians, "tob" -> Theatre of Blood)
		StringBuilder initials = new StringBuilder();
		for (String w : words)
		{
			if (!w.isEmpty())
			{
				initials.append(w.charAt(0));
			}
		}
		if (initials.toString().startsWith(qs) && qs.length() >= 2)
		{
			return 70;
		}
		// letters in order, with few gaps
		int qi = 0;
		int gaps = 0;
		int last = -1;
		for (int ci = 0; ci < cs.length() && qi < qs.length(); ci++)
		{
			if (cs.charAt(ci) == qs.charAt(qi))
			{
				if (last >= 0 && ci != last + 1)
				{
					gaps++;
				}
				last = ci;
				qi++;
			}
		}
		if (qi == qs.length() && qs.length() >= 3 && gaps <= qs.length() / 2)
		{
			return 40 - gaps;
		}
		return 0;
	}

	static String norm(String s)
	{
		if (s == null)
		{
			return "";
		}
		return s.toLowerCase(Locale.ROOT).replaceAll("['.()]", "").replaceAll("[^a-z0-9]+", " ").trim();
	}

	private static List<String> keywords(String... k)
	{
		List<String> out = new ArrayList<>();
		for (String s : k)
		{
			out.add(s.toLowerCase(Locale.ROOT));
		}
		return Collections.unmodifiableList(out);
	}

	private static List<String> keywords(List<String> k)
	{
		return keywords(k.toArray(new String[0]));
	}

	private static final class Scored
	{
		final Target target;
		final int score;
		final int index;

		Scored(Target target, int score, int index)
		{
			this.target = target;
			this.score = score;
			this.index = index;
		}
	}
}
