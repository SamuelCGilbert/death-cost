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
 * What happens to particular items on death. Items not listed here follow the general rules: tradeables go to
 * the grave or the killer, other untradeables go to the grave (PvM) or are kept (PvP, after the 2026-06-17
 * Trouver rework).
 *
 * <p>Sources (OSRS Wiki, read 2026-12-27; item IDs from the wiki's infobox_item bucket):
 * "(broken)" (PvP breakable items and repair costs), "(mangled)" (500k repair), "(l)" (locked items),
 * "Items Kept on Death" (always kept / never kept / exceptions), "Revenant Caves" (bracelet of ethereum),
 * "Barrows gloves" (130k rebuy), "Perdu" (barrelchest anchor 290k).
 */
public final class ItemRules
{
	/** Repairing a (mangled) item always costs 500k ("(mangled)"). */
	public static final long MANGLED_REPAIR = 500_000;
	/** Marker: ancient sceptre repairs cost 200k plus the GE price of an ancient staff ("(broken)" note). */
	public static final long SCEPTRE_REPAIR = -1;
	public static final long SCEPTRE_REPAIR_BASE = 200_000;
	public static final int ANCIENT_STAFF = 4675;
	/** Above this Wilderness level, high-tier breakables are lost unless locked ("(broken)"). */
	public static final int DEEP_WILDERNESS_LEVEL = 20;

	public enum Kind
	{
		/** Kept on every unsafe death and doesn't use a kept slot. */
		ALWAYS_KEPT,
		/** Kept on PvM deaths only (ash sanctifier, bonecrusher). */
		ALWAYS_KEPT_PVM,
		/** Kept on PvP deaths only (max cape). */
		ALWAYS_KEPT_PVP,
		/** Deleted on every unsafe death, even if it would be protected. */
		ALWAYS_LOST,
		/** Deleted on PvP deaths only (rune pouch, bolt pouch). */
		ALWAYS_LOST_PVP,
		/** Breaks in PvP; the victim pays the repair. */
		BREAKABLE,
		/** A locked (l) breakable: always kept in PvM; in PvP broken, or mangled above level 20 if high tier. */
		LOCKED_BREAKABLE,
		/** Turns into coins for the killer in PvP; the victim buys it again. */
		PVP_REBUY
	}

	/** One item's rule. */
	public static final class Rule
	{
		private final Kind kind;
		private final String name;
		private final long coins;
		private final boolean highTier;

		Rule(Kind kind, String name, long coins, boolean highTier)
		{
			this.kind = kind;
			this.name = name;
			this.coins = coins;
			this.highTier = highTier;
		}

		public Kind getKind()
		{
			return kind;
		}

		/** Wiki name of the base item. */
		public String getName()
		{
			return name;
		}

		/** Repair cost (BREAKABLE / LOCKED_BREAKABLE, or {@link #SCEPTRE_REPAIR}) or rebuy price (PVP_REBUY). */
		public long getCoins()
		{
			return coins;
		}

		/** Lost above level 20 unless locked; mangled there when locked. */
		public boolean isHighTier()
		{
			return highTier;
		}
	}

	private static final Map<Integer, Rule> RULES = new HashMap<>();

	static
	{
		// PvP breakables: (broken) page, "PvP breakable items" table, read 2026-12-27
		breakable("Fire cape", 150_000, false, ids(6570, 10566), ids(24223));
		breakable("Infernal cape", 225_000, true, ids(21295, 21297, 23622), ids(24224));
		breakable("Ava's assembler", 240_000, false, ids(22109), ids(24222));
		breakable("Masori assembler", 240_000, false, ids(27374), ids(27376));
		breakable("Dizana's quiver", 270_000, true, ids(28951), ids(28953));
		breakable("Blessed Dizana's quiver", 400_000, true, ids(28955), ids(28957));
		breakable("Imbued ancient cape", 96_000, false, ids(34633), ids(34637));
		breakable("Imbued Guthix cape", 96_000, false, ids(21793, 23603), ids(24249));
		breakable("Imbued Saradomin cape", 96_000, false, ids(21791, 23607), ids(24248));
		breakable("Imbued Zamorak cape", 96_000, false, ids(21795, 23605), ids(24250));
		breakable("Fire max cape", 150_000, false, ids(13329, 21186), ids(24134));
		breakable("Infernal max cape", 225_000, false, ids(21284, 21285), ids(24133));
		breakable("Assembler max cape", 240_000, false, ids(21898), ids(24135));
		breakable("Masori assembler max cape", 240_000, false, ids(27363), ids(27365));
		breakable("Dizana's max cape", 400_000, false, ids(28902), ids(28906));
		breakable("Imbued ancient max cape", 99_000, false, ids(34625), ids());
		breakable("Imbued Guthix max cape", 99_000, false, ids(21784), ids(24234));
		breakable("Imbued Saradomin max cape", 99_000, false, ids(21776), ids(24232));
		breakable("Imbued Zamorak max cape", 99_000, false, ids(21780), ids(24233));
		breakable("Bronze defender", 1_000, false, ids(8844), ids(24136));
		breakable("Iron defender", 2_000, false, ids(8845), ids(24137));
		breakable("Steel defender", 2_500, false, ids(8846), ids(24138));
		breakable("Black defender", 5_000, false, ids(8847), ids(24139));
		breakable("Mithril defender", 15_000, false, ids(8848), ids(24140));
		breakable("Adamant defender", 25_000, false, ids(8849), ids(24141));
		breakable("Rune defender", 35_000, false, ids(8850, 27185), ids(24142));
		breakable("Dragon defender", 240_000, false, ids(12954, 23597), ids(24143));
		breakable("Avernic defender", 600_000, false, ids(22322), ids(24186));
		breakable("Void knight mace", 20_000, false, ids(8841), ids(24181));
		breakable("Void melee helm", 160_000, true, ids(11665), ids(24185, 27007));
		breakable("Void mage helm", 160_000, true, ids(11663), ids(24183, 27005));
		breakable("Void ranger helm", 160_000, true, ids(11664), ids(24184, 27006));
		breakable("Void knight top", 180_000, true, ids(8839), ids(24177, 27000));
		breakable("Void knight robe", 180_000, true, ids(8840), ids(24179, 27001));
		breakable("Elite void top", 250_000, true, ids(13072), ids(24178, 27003));
		breakable("Elite void robe", 250_000, true, ids(13073), ids(24180, 27004));
		breakable("Void knight gloves", 120_000, true, ids(8842), ids(24182, 27002));
		// Decorative magic armour: no item ID on the wiki, skipped
		// Decorative ranged armour: no item ID on the wiki, skipped
		breakable("Guthix halo", 25_000, false, ids(12639, 27163), ids(24171));
		breakable("Saradomin halo", 25_000, false, ids(12637, 27165), ids(24169));
		breakable("Zamorak halo", 25_000, false, ids(12638, 27164), ids(24170));
		breakable("Armadyl halo", 25_000, false, ids(24192), ids(24194));
		breakable("Bandos halo", 25_000, false, ids(24195), ids(24197));
		breakable("Seren halo", 25_000, false, ids(24198), ids(24200));
		breakable("Ancient halo", 25_000, false, ids(24201), ids(24203));
		breakable("Brassica halo", 25_000, false, ids(24204), ids(24206));
		breakable("Fighter torso", 150_000, true, ids(10551, 34613), ids(24175, 28069));
		breakable("Fighter hat", 45_000, false, ids(10548), ids(24173));
		breakable("Ranger hat", 45_000, false, ids(10550), ids(24174));
		breakable("Runner hat", 40_005, false, ids(10549), ids(24533));
		breakable("Healer hat", 45_000, false, ids(10547), ids(24172));
		breakable("Penance skirt", 20_000, false, ids(10555), ids(24176));
		breakable("Ancient sceptre", SCEPTRE_REPAIR, true, ids(27624), ids(27626));
		breakable("Blood ancient sceptre", SCEPTRE_REPAIR, true, ids(28260), ids(28473));
		breakable("Smoke ancient sceptre", SCEPTRE_REPAIR, true, ids(28264), ids(28475));
		breakable("Ice ancient sceptre", SCEPTRE_REPAIR, true, ids(28262), ids(28474));
		breakable("Shadow ancient sceptre", SCEPTRE_REPAIR, true, ids(28266), ids(28476));
		breakable("Barronite mace", 10_500, false, ids(25641), ids(25643));
		// Always kept, PvM and PvP: Items Kept on Death, "Items that are always kept"
		alwaysKept("Blisterwood stake", 33716);
		alwaysKept("Amulet of the Eye", 26914, 26990, 26992, 26994);
		// Butler's uniform (top): no item ID on the wiki, skipped
		// Butler's uniform (bottom): no item ID on the wiki, skipped
		alwaysKept("Crystal chime", 28577);
		alwaysKept("Dark squall hood", 29566);
		alwaysKept("Dark squall robe top", 29568);
		alwaysKept("Dark squall robe bottom", 29570);
		// Door key (Witch's House): no item ID on the wiki, skipped
		alwaysKept("Emissary hood", 29868);
		alwaysKept("Emissary robe top", 29870);
		alwaysKept("Emissary robe bottom", 29872);
		alwaysKept("Emissary sandals", 29874);
		alwaysKept("Giantsoul amulet", 30638);
		alwaysKept("Old school bond", 13190);
		alwaysKept("Sapphire lantern", 4700, 4701, 4702);
		alwaysKept("Skavid map", 2376);
		alwaysKept("Steel key ring", 4446);
		alwaysKept("Strange old lockpick", 24738);
		alwaysKept("Captain's log", 31985, 31986, 35060, 35061);
		alwaysKept("Spyglass", 31803);
		alwaysKept("Crowbar", 31807);
		alwaysKept("Current duck", 31805);
		alwaysKept("Boat bottle (full)", 31992);
		alwaysKept("Jeweller's chisel", 34024);
		alwaysKept("Old school bond (untradeable)", 13192);
		// Locked rune pouches stay in the inventory on any death; their runes are still lost in PvP ((l) page)
		alwaysKept("Rune pouch (l)", 24416);
		alwaysKept("Divine rune pouch (l)", 27509);
		// Always kept in PvM only / PvP only: Items Kept on Death, "Exceptions"
		alwaysKeptPvm("Ash sanctifier", 25781);
		alwaysKeptPvm("Bonecrusher", 13116);
		alwaysKeptPvm("Bonecrusher necklace", 22986);
		alwaysKeptPvp("Max cape", 13280, 13342);
		// Never kept: Items Kept on Death, "Items that are never kept"; bracelet of ethereum: Revenant Caves page
		alwaysLost("Clue box", 12789);
		alwaysLost("Looting bag", 11941, 22586);
		alwaysLost("Chronicle", 13660);
		alwaysLost("Flamtaer bag", 12854);
		alwaysLost("Bracelet of ethereum", 21816);
		alwaysLost("Bracelet of ethereum (uncharged)", 21817);
		alwaysLostPvp("Rune pouch", 12791, 23650, 27086, 30692);
		alwaysLostPvp("Divine rune pouch", 27281);
		alwaysLostPvp("Bolt pouch", 9433);
		// Purchasable quest rewards with combat stats turn into coins for the killer ("Items Kept on Death"):
		// the victim pays the shop price to get them back
		rebuy("Barrows gloves", 130_000, 7462);
		rebuy("Barrelchest anchor", 290_000, 10887);
	}

	private ItemRules()
	{
	}

	/** The rule for an item ID (unnoted), or null when the general rules apply. */
	public static Rule get(int itemId)
	{
		return RULES.get(itemId);
	}

	public static Map<Integer, Rule> all()
	{
		return Collections.unmodifiableMap(RULES);
	}

	private static int[] ids(int... ids)
	{
		return ids;
	}

	private static void breakable(String name, long repair, boolean highTier, int[] ids, int[] lockedIds)
	{
		for (int id : ids)
		{
			RULES.put(id, new Rule(Kind.BREAKABLE, name, repair, highTier));
		}
		for (int id : lockedIds)
		{
			RULES.put(id, new Rule(Kind.LOCKED_BREAKABLE, name, repair, highTier));
		}
	}

	private static void put(Kind kind, String name, int... ids)
	{
		for (int id : ids)
		{
			RULES.put(id, new Rule(kind, name, 0, false));
		}
	}

	private static void alwaysKept(String name, int... ids)
	{
		put(Kind.ALWAYS_KEPT, name, ids);
	}

	private static void alwaysKeptPvm(String name, int... ids)
	{
		put(Kind.ALWAYS_KEPT_PVM, name, ids);
	}

	private static void alwaysKeptPvp(String name, int... ids)
	{
		put(Kind.ALWAYS_KEPT_PVP, name, ids);
	}

	private static void alwaysLost(String name, int... ids)
	{
		put(Kind.ALWAYS_LOST, name, ids);
	}

	private static void alwaysLostPvp(String name, int... ids)
	{
		put(Kind.ALWAYS_LOST_PVP, name, ids);
	}

	private static void rebuy(String name, long price, int... ids)
	{
		for (int id : ids)
		{
			RULES.put(id, new Rule(Kind.PVP_REBUY, name, price, false));
		}
	}
}
