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
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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

	static
	{
		List<Target> t = new ArrayList<>();
		for (Location l : Location.values())
		{
			if (l != Location.DEFAULT)
			{
				t.add(new Target(l.getDisplayName(), l, 0, keywords(Location.aliasesOf(l))));
			}
		}
		// ordinary grave deaths (no retrieval service, not safe)
		for (String boss : new String[]{
			"General Graardor", "Commander Zilyana", "K'ril Tsutsaroth", "Kree'arra", "Cerberus", "Kraken",
			"Thermonuclear smoke devil", "Abyssal Sire", "Kalphite Queen", "Corporeal Beast", "Dagannoth Kings",
			"Sarachnis", "Barrows", "Giant Mole", "Phantom Muspah", "Araxxor", "The Hueycoatl", "Scurrius",
			"Royal Titans", "Amoxliatl", "Moons of Peril", "Skotizo", "Obor", "Bryophyta", "Tormented demons",
			"Wintertodt", "Zalcano", "King Black Dragon", "Slayer task (anywhere else)"})
		{
			t.add(new Target(boss, Location.DEFAULT, 0, Collections.emptyList()));
		}
		// Wilderness: only "20 or below" vs "above 20" changes the rules ("(broken)")
		List<String> wild = keywords("wildy", "pvp", "pk", "wilderness boss", "callisto", "artio", "venenatis",
			"spindel", "vetion", "calvarion", "scorpia", "chaos elemental", "chaos fanatic", "crazy archaeologist");
		t.add(new Target("Wilderness, level 20 or below (PvP)", Location.DEFAULT, ItemRules.DEEP_WILDERNESS_LEVEL, wild));
		t.add(new Target("Wilderness, above level 20 (PvP)", Location.DEFAULT, ItemRules.DEEP_WILDERNESS_LEVEL + 1, wild));
		ALL = Collections.unmodifiableList(t);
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
