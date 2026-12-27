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
package com.deathcost;

import com.deathcost.engine.AccountType;
import com.deathcost.engine.CostLine;
import com.deathcost.engine.DeathEstimate;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.ItemOutcome;
import com.deathcost.engine.Location;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns PluginMessage maps into engine inputs and estimates back into maps. No client calls, so it is unit-tested.
 * The message format is documented in README.md ("For other plugins").
 */
final class ApiCodec
{
	static final String NAMESPACE = "deathcost";
	static final String REQUEST = "estimate";
	static final String REPLY = "estimateResult";
	static final String PING = "ping";
	static final String READY = "ready";
	static final int VERSION = 1;

	private ApiCodec()
	{
	}

	/**
	 * Reads "items": a List of Maps with "id" and optional "quantity" (default 1), a List of Numbers (quantity 1
	 * each), or a Map of id to quantity.
	 */
	static List<int[]> items(Object raw)
	{
		List<int[]> out = new ArrayList<>();
		if (raw instanceof Map)
		{
			for (Map.Entry<?, ?> e : ((Map<?, ?>) raw).entrySet())
			{
				Integer id = toInt(e.getKey());
				Integer qty = toInt(e.getValue());
				if (id != null)
				{
					out.add(new int[]{id, qty == null ? 1 : qty});
				}
			}
		}
		else if (raw instanceof Collection)
		{
			for (Object o : (Collection<?>) raw)
			{
				if (o instanceof Map)
				{
					Map<?, ?> m = (Map<?, ?>) o;
					Integer id = toInt(m.get("id"));
					Integer qty = toInt(m.get("quantity"));
					if (id != null)
					{
						out.add(new int[]{id, qty == null ? 1 : qty});
					}
				}
				else
				{
					Integer id = toInt(o);
					if (id != null)
					{
						out.add(new int[]{id, 1});
					}
				}
			}
		}
		else if (raw instanceof int[])
		{
			for (int id : (int[]) raw)
			{
				out.add(new int[]{id, 1});
			}
		}
		out.removeIf(iq -> iq[0] <= 0 || iq[1] <= 0);
		return out;
	}

	/**
	 * Applies the request's optional fields on top of the player's current situation. Unknown location names are
	 * an error rather than a silent default.
	 */
	static DeathScenario scenario(Map<String, Object> data, DeathScenario current)
	{
		DeathScenario.DeathScenarioBuilder b = current.toBuilder();
		Object loc = data.get("location");
		if (loc != null && !"CURRENT".equalsIgnoreCase(loc.toString()))
		{
			Location l = location(loc.toString());
			if (l == null)
			{
				throw new IllegalArgumentException("unknown location: " + loc);
			}
			b.location(l);
			// a named place replaces the current spot, so drop the current Wilderness/PvP-world state unless given
			b.wildernessLevel(0).pvpWorld(false);
		}
		Object monster = data.get("monster");
		if (loc == null && monster != null)
		{
			// a monster we don't know is fought somewhere ordinary: a grave death, not an error
			b.location(Location.fromMonster(monster.toString())).wildernessLevel(0).pvpWorld(false);
		}
		Integer region = toInt(data.get("regionId"));
		if (region != null)
		{
			b.location(Location.fromRegion(region)).wildernessLevel(0).pvpWorld(false);
		}
		Integer wildy = toInt(data.get("wildernessLevel"));
		if (wildy != null)
		{
			b.wildernessLevel(Math.max(0, wildy));
		}
		Boolean v;
		if ((v = toBool(data.get("pvpWorld"))) != null)
		{
			b.pvpWorld(v);
		}
		if ((v = toBool(data.get("highRisk"))) != null)
		{
			b.highRisk(v);
		}
		if ((v = toBool(data.get("skulled"))) != null)
		{
			b.skulled(v);
		}
		else if (wearsSkullItem(data.get("items")))
		{
			// the amulet of avarice and the cape of skulls skull you while worn (OSRS Wiki, "Amulet of avarice")
			b.skulled(true);
		}
		if ((v = toBool(data.get("protectItem"))) != null)
		{
			b.protectItem(v);
		}
		if ((v = toBool(data.get("toaDeathInvocations"))) != null)
		{
			b.toaDeathInvocations(v);
		}
		if ((v = toBool(data.get("tobEntryMode"))) != null)
		{
			b.tobEntryMode(v);
		}
		Object acct = data.get("accountType");
		if (acct != null)
		{
			try
			{
				b.accountType(AccountType.valueOf(acct.toString().trim().toUpperCase(Locale.ROOT)));
			}
			catch (IllegalArgumentException e)
			{
				throw new IllegalArgumentException("unknown accountType: " + acct);
			}
		}
		Integer kc = toInt(data.get("killCount"));
		if (kc != null)
		{
			b.killCount(kc);
		}
		return b.build();
	}

	static final int AMULET_OF_AVARICE = 22557;
	static final int CAPE_OF_SKULLS = 23351;

	private static boolean wearsSkullItem(Object rawItems)
	{
		for (int[] iq : items(rawItems))
		{
			if (iq[0] == AMULET_OF_AVARICE || iq[0] == CAPE_OF_SKULLS)
			{
				return true;
			}
		}
		return false;
	}

	/** Who kills you, if the request says; null means "assume a player in PvP areas". */
	static Boolean killedByPlayer(Map<String, Object> data)
	{
		return toBool(data.get("killedByPlayer"));
	}

	/** Matches an enum name ("VORKATH") or a display name ("Vorkath"), ignoring case and punctuation. */
	static Location location(String name)
	{
		Location l = Location.fromName(name);
		if (l != null)
		{
			return l;
		}
		String want = Location.norm(name);
		for (Location c : Location.values())
		{
			if (Location.norm(c.name()).equals(want) || Location.norm(c.getDisplayName()).equals(want))
			{
				return c;
			}
		}
		for (Location c : Location.values())
		{
			// "The Nightmare / Phosani's Nightmare" also answers to either name
			for (String part : c.getDisplayName().split("/"))
			{
				if (Location.norm(part).equals(want))
				{
					return c;
				}
			}
		}
		return null;
	}

	static Map<String, Object> reply(Object requestId, Object source, EstimateSet set)
	{
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("version", VERSION);
		m.put("requestId", requestId);
		m.put("target", source);
		m.put("ok", true);
		DeathEstimate e = set.getMain();
		m.put("context", e.getContext());
		m.put("kind", e.getKind().name());
		m.put("pvp", e.isPvp());
		m.put("totalCost", e.getTotalCost());
		m.put("estimate", e.isEstimate());
		m.put("keptSlots", e.getKeptSlots());
		m.put("riskedValue", e.getRiskedValue());
		m.put("breakdown", lines(e.getBreakdown()));
		m.put("alternatives", lines(e.getAlternatives()));
		List<Map<String, Object>> items = new ArrayList<>();
		for (ItemOutcome o : e.getItems())
		{
			Map<String, Object> i = new LinkedHashMap<>();
			i.put("id", o.getId());
			i.put("name", o.getName());
			i.put("quantity", o.getQuantity());
			i.put("fate", o.getFate().name());
			i.put("value", o.getValue());
			i.put("cost", o.getCost());
			items.add(i);
		}
		m.put("items", items);
		m.put("notes", new ArrayList<>(e.getNotes()));
		List<Map<String, Object>> special = new ArrayList<>();
		for (com.deathcost.engine.SpecialCase c : e.getSpecialCases())
		{
			Map<String, Object> sc = new LinkedHashMap<>();
			sc.put("title", c.getTitle());
			sc.put("detail", c.getDetail());
			sc.put("items", new ArrayList<>(c.getItems()));
			special.add(sc);
		}
		m.put("specialCases", special);
		boolean pi = set.getScenario().isProtectItem();
		DeathEstimate other = set.getOtherProtectItem();
		m.put("withProtectItem", pi ? e.getTotalCost() : other == null ? e.getTotalCost() : other.getTotalCost());
		m.put("withoutProtectItem", !pi ? e.getTotalCost() : other == null ? e.getTotalCost() : other.getTotalCost());
		if (set.getKilledByMonster() != null)
		{
			m.put("ifKilledByMonster", set.getKilledByMonster().getTotalCost());
		}
		return m;
	}

	static Map<String, Object> error(Object requestId, Object source, String message)
	{
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("version", VERSION);
		m.put("requestId", requestId);
		m.put("target", source);
		m.put("ok", false);
		m.put("error", message);
		return m;
	}

	private static List<Map<String, Object>> lines(List<CostLine> lines)
	{
		List<Map<String, Object>> out = new ArrayList<>();
		for (CostLine l : lines)
		{
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("label", l.getLabel());
			m.put("coins", l.getCoins());
			m.put("estimate", l.isEstimate());
			out.add(m);
		}
		return out;
	}

	static Integer toInt(Object o)
	{
		if (o instanceof Number)
		{
			return ((Number) o).intValue();
		}
		if (o instanceof String)
		{
			try
			{
				return Integer.parseInt(((String) o).trim());
			}
			catch (NumberFormatException e)
			{
				return null;
			}
		}
		return null;
	}

	static Boolean toBool(Object o)
	{
		if (o instanceof Boolean)
		{
			return (Boolean) o;
		}
		if (o instanceof String)
		{
			return Boolean.parseBoolean(((String) o).trim());
		}
		return null;
	}
}
