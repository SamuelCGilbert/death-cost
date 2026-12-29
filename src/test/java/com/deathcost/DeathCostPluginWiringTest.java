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

import com.google.inject.Guice;
import com.google.inject.testing.fieldbinder.Bind;
import com.google.inject.testing.fieldbinder.BoundFieldModule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.WorldType;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.overlay.OverlayManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Wires the plugin with a mocked client and sends a real PluginMessage through it, as Loadout Lab would.
 */
public class DeathCostPluginWiringTest
{
	@Bind
	private final Client client = mock(Client.class);
	@Bind
	private final ItemManager itemManager = mock(ItemManager.class);
	@Bind
	private final ConfigManager configManager = mock(ConfigManager.class);
	@Bind
	private final ClientThread clientThread = mock(ClientThread.class);
	@Bind
	private final OverlayManager overlayManager = mock(OverlayManager.class);
	@Bind
	private final ClientToolbar clientToolbar = mock(ClientToolbar.class);
	@Bind
	private final DeathCostConfig config = mock(DeathCostConfig.class);
	@Bind
	private final EventBus eventBus = new EventBus();
	@Bind
	private final PluginManager pluginManager = mock(PluginManager.class);

	@Inject
	private DeathCostPlugin plugin;

	private final List<PluginMessage> replies = new ArrayList<>();

	@Before
	public void setUp()
	{
		Guice.createInjector(BoundFieldModule.of(this)).injectMembers(this);
		eventBus.register(plugin);
		eventBus.register(PluginMessage.class, m ->
		{
			if ("estimateResult".equals(m.getName()))
			{
				replies.add(m);
			}
		}, 0);
		doAnswer(inv ->
		{
			((Runnable) inv.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		when(client.getWorldType()).thenReturn(EnumSet.noneOf(WorldType.class));
		when(itemManager.canonicalize(anyInt())).thenAnswer(inv -> inv.getArgument(0));
		when(itemManager.getItemComposition(anyInt())).thenAnswer(inv ->
		{
			int id = inv.getArgument(0);
			ItemComposition c = mock(ItemComposition.class);
			when(c.getName()).thenReturn("Item " + id);
			when(c.isTradeable()).thenReturn(id != 21295);
			return c;
		});
		Map<Integer, Long> prices = new HashMap<>();
		prices.put(20997, 1_400_000_000L);
		prices.put(22325, 900_000_000L);
		prices.put(26382, 250_000_000L);
		prices.put(12926, 5_000_000L);
		when(itemManager.getItemPrice(anyInt())).thenAnswer(inv -> prices.getOrDefault((int) inv.getArgument(0), 0L));
	}

	private Map<String, Object> request(Object location)
	{
		Map<String, Object> data = new HashMap<>();
		data.put("requestId", "t1");
		data.put("items", Arrays.asList(20997, 22325, 26382, 12926, 21295));
		data.put("location", location);
		return data;
	}

	@Test
	public void answersEstimateRequests()
	{
		eventBus.post(new PluginMessage("deathcost", "estimate", request("Vorkath")));
		assertEquals(1, replies.size());
		Map<String, Object> r = replies.get(0).getData();
		assertEquals(true, r.get("ok"));
		assertEquals("t1", r.get("requestId"));
		// tbow, scythe, torva kept; blowpipe + infernal cape to Torfinn for 100k
		assertEquals(100_000L, r.get("totalCost"));
		// with Protect Item the infernal cape (untradeable, worth 0) still goes to Torfinn, so still 100k
		assertEquals(100_000L, r.get("withProtectItem"));
	}

	@Test
	public void wildernessRequestsCountRepairsAndLosses()
	{
		Map<String, Object> data = request(null);
		data.put("wildernessLevel", 15);
		data.put("skulled", true);
		eventBus.post(new PluginMessage("deathcost", "estimate", data));
		Map<String, Object> r = replies.get(0).getData();
		assertEquals(true, r.get("pvp"));
		assertEquals(1_400_000_000L + 900_000_000L + 250_000_000L + 5_000_000L + 225_000L, r.get("totalCost"));
		assertNotNull(r.get("ifKilledByMonster"));
	}

	@Test
	public void badRequestsGetAnError()
	{
		eventBus.post(new PluginMessage("deathcost", "estimate", request("Nowhere")));
		Map<String, Object> r = replies.get(0).getData();
		assertEquals(false, r.get("ok"));
		assertTrue(r.get("error").toString().contains("Nowhere"));
	}
}
