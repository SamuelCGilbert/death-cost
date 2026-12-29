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
import com.deathcost.engine.DeathItem;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.Location;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ApiCodecTest
{
	private static Map<String, Object> item(int id, int qty)
	{
		Map<String, Object> m = new HashMap<>();
		m.put("id", id);
		m.put("quantity", qty);
		return m;
	}

	@Test
	public void readsItemFormats()
	{
		List<int[]> a = ApiCodec.items(Arrays.asList(item(4151, 1), item(11230, 500)));
		assertEquals(2, a.size());
		assertEquals(500, a.get(1)[1]);

		List<int[]> b = ApiCodec.items(Arrays.asList(4151, 6570));
		assertEquals(6570, b.get(1)[0]);
		assertEquals(1, b.get(1)[1]);

		Map<Integer, Integer> map = new LinkedHashMap<>();
		map.put(995, 1_000_000);
		map.put(-1, 5);
		assertEquals(1, ApiCodec.items(map).size());
	}

	@Test
	public void namedLocationReplacesCurrentSpot()
	{
		DeathScenario current = DeathScenario.builder().wildernessLevel(30).skulled(true).build();
		Map<String, Object> data = new HashMap<>();
		data.put("location", "Vorkath");
		DeathScenario s = ApiCodec.scenario(data, current);
		assertEquals(Location.VORKATH, s.getLocation());
		assertEquals(0, s.getWildernessLevel());
		// player state the request leaves out comes from the client
		assertTrue(s.isSkulled());
	}

	@Test
	public void locationNamesAreForgiving()
	{
		assertEquals(Location.NIGHTMARE, ApiCodec.location("Phosani's Nightmare"));
		assertEquals(Location.THE_LEVIATHAN, ApiCodec.location("leviathan"));
		assertEquals(Location.TOMBS_OF_AMASCUT, ApiCodec.location("TOMBS_OF_AMASCUT"));
		assertNull(ApiCodec.location("Nowhere"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void unknownLocationIsAnError()
	{
		Map<String, Object> data = new HashMap<>();
		data.put("location", "Nowhere");
		ApiCodec.scenario(data, DeathScenario.builder().build());
	}

	@Test
	public void overridesPlayerState()
	{
		Map<String, Object> data = new HashMap<>();
		data.put("wildernessLevel", 25);
		data.put("protectItem", true);
		data.put("accountType", "ironman");
		data.put("killCount", 3);
		DeathScenario s = ApiCodec.scenario(data, DeathScenario.builder().build());
		assertEquals(25, s.getWildernessLevel());
		assertTrue(s.isProtectItem());
		assertEquals(AccountType.IRONMAN, s.getAccountType());
		assertEquals(Integer.valueOf(3), s.getKillCount());
	}

	@Test
	public void replyCarriesTotalsAndBothProtectItemCases()
	{
		List<DeathItem> items = Arrays.asList(
			new DeathItem(20997, "Twisted bow", 1, 1_400_000_000L, true),
			new DeathItem(22325, "Scythe of vitur", 1, 900_000_000L, true),
			new DeathItem(26382, "Torva full helm", 1, 250_000_000L, true),
			new DeathItem(12926, "Toxic blowpipe", 1, 5_000_000L, true));
		DeathScenario wildy = DeathScenario.builder().wildernessLevel(10).build();
		Map<String, Object> r = ApiCodec.reply("req-1", null, EstimateSet.compute(items, wildy, null));
		assertEquals("req-1", r.get("requestId"));
		assertEquals(true, r.get("pvp"));
		assertEquals(5_000_000L, r.get("totalCost"));
		assertEquals(5_000_000L, r.get("withoutProtectItem"));
		assertEquals(0L, r.get("withProtectItem"));
		// a monster kill in the Wilderness is a grave death: blowpipe 5m -> 10k
		assertEquals(10_000L, r.get("ifKilledByMonster"));

		Map<String, Object> monsterOnly = ApiCodec.reply("req-2", null, EstimateSet.compute(items, wildy, false));
		assertFalse((Boolean) monsterOnly.get("pvp"));
		assertFalse(monsterOnly.containsKey("ifKilledByMonster"));
	}

	@Test
	public void monstersMapToPlaces()
	{
		assertEquals(Location.INFERNO, Location.fromMonster("TzKal-Zuk"));
		assertEquals(Location.THEATRE_OF_BLOOD, Location.fromMonster("Verzik Vitur"));
		assertEquals(Location.VARDORVIS, Location.fromMonster("Vardorvis (Awakened)"));
		assertEquals(Location.VORKATH, Location.fromMonster("Vorkath"));
		assertEquals(Location.NIGHTMARE, Location.fromMonster("Phosani's Nightmare"));
		assertEquals(Location.DEFAULT, Location.fromMonster("Abyssal demon"));
	}

	/** Loadout Lab sends the wiki's monster names: waves, adds and "(place)" versions must land in their place. */
	@Test
	public void raidAndMinigameMonstersMapToTheirPlace()
	{
		assertEquals(Location.NIGHTMARE_ZONE, Location.fromMonster("Dagannoth mother (Nightmare Zone)"));
		assertEquals(Location.NIGHTMARE_ZONE, Location.fromMonster("The Kendal (Nightmare Zone)"));
		assertEquals(Location.PEST_CONTROL, Location.fromMonster("Portal (Pest Control)"));
		assertEquals(Location.SOUL_WARS, Location.fromMonster("Forgotten Soul (Soul Wars)"));
		assertEquals(Location.CHAMBERS_OF_XERIC, Location.fromMonster("Guardian (Chambers of Xeric)"));
		assertEquals(Location.TOMBS_OF_AMASCUT, Location.fromMonster("Scarab Swarm (Tombs of Amascut)"));
		assertEquals(Location.NIGHTMARE, Location.fromMonster("Husk (Phosani's Nightmare)"));
		assertEquals(Location.NIGHTMARE, Location.fromMonster("Totem (The Nightmare)"));
		assertEquals(Location.FORTIS_COLOSSEUM, Location.fromMonster("Minotaur (Fortis Colosseum)"));
		assertEquals(Location.INFERNO, Location.fromMonster("Jal-Nib"));
		assertEquals(Location.INFERNO, Location.fromMonster("Jal-AkRek-Ket"));
		assertEquals(Location.FIGHT_CAVE, Location.fromMonster("Tz-Kih"));
		assertEquals(Location.FIGHT_CAVE, Location.fromMonster("Ket-Zek"));
		assertEquals(Location.GAUNTLET, Location.fromMonster("Corrupted Dark Beast"));
		assertEquals(Location.GAUNTLET, Location.fromMonster("Crystalline Wolf"));
		assertEquals(Location.THEATRE_OF_BLOOD, Location.fromMonster("Nylocas Ischyros"));
		assertEquals(Location.TOMBS_OF_AMASCUT, Location.fromMonster("Akkha's Shadow"));
		assertEquals(Location.BARBARIAN_ASSAULT, Location.fromMonster("Penance Fighter"));
		// a tag that isn't a place keeps the bare name's place
		assertEquals(Location.VARDORVIS, Location.fromMonster("Vardorvis (Awakened)"));
		assertEquals(Location.DEFAULT, Location.fromMonster("Gryphon (Troubled Tortugans)"));
		assertEquals(Location.DEFAULT, Location.fromMonster("Zalcano"));
	}

	@Test
	public void unknownMonsterIsAGraveDeathNotAnError()
	{
		Map<String, Object> data = new HashMap<>();
		data.put("monster", "Abyssal demon");
		assertEquals(Location.DEFAULT, ApiCodec.scenario(data, DeathScenario.builder().location(Location.VORKATH).build()).getLocation());
	}

	@Test
	public void avariceMeansSkulled()
	{
		Map<String, Object> data = new HashMap<>();
		data.put("items", Arrays.asList(ApiCodec.AMULET_OF_AVARICE, 4151));
		assertTrue(ApiCodec.scenario(data, DeathScenario.builder().build()).isSkulled());
		data.put("skulled", false);
		assertFalse(ApiCodec.scenario(data, DeathScenario.builder().build()).isSkulled());
	}

	@Test
	public void sourceIsEchoedAsTarget()
	{
		Map<String, Object> r = ApiCodec.reply("r", "Loadout Lab", EstimateSet.compute(
			Arrays.asList(new DeathItem(4151, "Abyssal whip", 1, 1_000_000L, true)), DeathScenario.builder().build(), null));
		assertEquals("Loadout Lab", r.get("target"));
	}
}
