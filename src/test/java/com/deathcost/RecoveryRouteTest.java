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

import com.deathcost.engine.DeathItem;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.Places;
import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.Tile;
import com.google.inject.Guice;
import com.google.inject.testing.fieldbinder.Bind;
import com.google.inject.testing.fieldbinder.BoundFieldModule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The recovery route and the after-death guide, against a stand-in Shortest Path on a real event bus. */
public class RecoveryRouteTest
{
	@PluginDescriptor(name = "Shortest Path")
	static class FakeShortestPath extends Plugin
	{
	}

	@Bind
	private final Client client = mock(Client.class);
	@Bind
	private final ConfigManager configManager = mock(ConfigManager.class);
	@Bind
	private final PluginManager pluginManager = mock(PluginManager.class);
	@Bind
	private final DeathCostConfig config = mock(DeathCostConfig.class);
	@Bind
	private final EventBus eventBus = new EventBus();

	@Inject
	private RecoveryPlanner planner;
	@Inject
	private GraveGuide guide;
	@Inject
	private ShortestPath shortestPath;

	private final List<PluginMessage> sent = new ArrayList<>();
	private final Map<Integer, Integer> varbits = new HashMap<>();
	private int tick = 100;
	private int graveMarker = -1;

	private static final List<DeathItem> GEAR = Arrays.asList(
		new DeathItem(20997, "Twisted bow", 1, 1_400_000_000L, true),
		new DeathItem(22325, "Scythe of vitur", 1, 900_000_000L, true),
		new DeathItem(26382, "Torva full helm", 1, 250_000_000L, true),
		new DeathItem(12926, "Toxic blowpipe", 1, 5_000_000L, true),
		new DeathItem(13342, "Fremennik sea boots 4", 1, 1L, false));

	@Before
	public void setUp()
	{
		Guice.createInjector(BoundFieldModule.of(this)).injectMembers(this);
		eventBus.register(PluginMessage.class, m ->
		{
			if (ShortestPath.NAMESPACE.equals(m.getNamespace()) && !"result".equals(m.getName())
				&& !"currentTarget".equals(m.getName()))
			{
				sent.add(m);
			}
		}, 0);
		Plugin sp = new FakeShortestPath();
		when(pluginManager.getPlugins()).thenReturn(Collections.singletonList(sp));
		when(pluginManager.isPluginEnabled(sp)).thenReturn(true);
		when(client.getVarbitValue(anyInt())).thenAnswer(inv -> varbits.getOrDefault((int) inv.getArgument(0), 0));
		when(client.getTickCount()).thenAnswer(inv -> tick);
		when(client.getVarcIntValue(VarClientID.WORLDMAP_GRAVESTONE)).thenAnswer(inv -> graveMarker);
		when(config.guideToGrave()).thenReturn(true);
	}

	private static Places.Target place(String q)
	{
		return Places.search(q, 1).get(0);
	}

	private static EstimateSet at(Places.Target t)
	{
		return EstimateSet.compute(GEAR, DeathScenario.builder().location(t.getLocation())
			.wildernessLevel(t.getWildernessLevel()).build(), null);
	}

	private void answer(String name, Map<String, Object> data)
	{
		shortestPath.onMessage(new PluginMessage(ShortestPath.NAMESPACE, name, data));
	}

	@Test
	public void asksShortestPathFromTheRespawnPointAndShowsTheRoute()
	{
		Places.Target vorkath = place("vorkath");
		RecoveryPlan asking = planner.plan(at(vorkath), vorkath, 1);
		assertEquals(RecoveryPlan.Status.ASKING, asking.getStatus());
		assertTrue(asking.isRespawnAssumed());
		assertEquals(1, sent.size());
		PluginMessage query = sent.get(0);
		assertEquals("query", query.getName());
		assertEquals(new WorldPoint(3221, 3218, 0), query.getData().get("start"));
		assertEquals(2, ((Collection<?>) query.getData().get("target")).size());

		Map<String, Object> result = new HashMap<>();
		result.put("id", query.getData().get("id"));
		result.put("reached", true);
		result.put("bankVisited", true);
		result.put("cost", 300);
		Map<String, Object> boots = new HashMap<>();
		boots.put("displayInfo", "Fremennik sea boots: Rellekka");
		Map<String, Object> ladder = new HashMap<>();
		ladder.put("objectInfo", "Climb-down Ladder 16680");
		result.put("transports", Arrays.asList(boots, ladder));
		answer("result", result);

		RecoveryPlan route = planner.plan(at(vorkath), vorkath, 1);
		assertEquals(RecoveryPlan.Status.ROUTE, route.getStatus());
		assertEquals(Arrays.asList("Bank first", "Fremennik sea boots: Rellekka", "Climb down ladder"),
			route.getSteps().stream().map(RecoveryPlan.Step::getText).collect(java.util.stream.Collectors.toList()));
		assertEquals(3, route.minutes());
		// the same question isn't asked twice
		assertEquals(1, sent.size());
	}

	@Test
	public void usesTheRespawnVarbitOrShortestPathsSetting()
	{
		varbits.put(668, 1);
		assertEquals(com.deathcost.engine.Respawn.FALADOR, planner.respawn().getPoint());
		varbits.clear();
		when(configManager.getRSProfileConfiguration("shortestpath", "respawnPoint")).thenReturn("PRIFDDINAS");
		assertEquals(com.deathcost.engine.Respawn.PRIFDDINAS, planner.respawn().getPoint());
	}

	@Test
	public void saysWhenShortestPathIsMissing()
	{
		when(pluginManager.getPlugins()).thenReturn(Collections.emptyList());
		Places.Target cerb = place("cerberus");
		assertEquals(RecoveryPlan.Status.NO_SHORTEST_PATH, planner.plan(at(cerb), cerb, 1).getStatus());
		assertTrue(sent.isEmpty());
	}

	@Test
	public void guidesToTheGraveMarkerThenClearsItsOwnRoute()
	{
		Places.Target cerb = place("cerberus");
		guide.onDeath(planner.plan(at(cerb), cerb, 1));
		sent.clear();
		when(client.getLocalPlayer()).thenReturn(mock(Player.class));
		Tile grave = Tile.of(2873, 9847, 0);
		tick += 6;
		varbits.put(VarbitID.GRAVESTONE_VISIBLE, 1);
		graveMarker = grave.pack();
		guide.onTick();
		assertEquals(1, sent.size());
		assertEquals("path", sent.get(0).getName());
		assertEquals(new WorldPoint(2873, 9847, 0), sent.get(0).getData().get("target"));
		assertEquals("your grave", guide.getGuidingTo());

		// grave collected: check Shortest Path still shows our route, then clear it
		varbits.put(VarbitID.GRAVESTONE_VISIBLE, 0);
		guide.onTick();
		assertEquals("getTarget", sent.get(1).getName());
		Map<String, Object> current = new HashMap<>();
		current.put("id", sent.get(1).getData().get("id"));
		current.put("set", true);
		current.put("target", Collections.singletonList(new WorldPoint(2873, 9847, 0)));
		answer("currentTarget", current);
		assertEquals("clear", sent.get(2).getName());
	}

	@Test
	public void leavesSomeoneElsesRouteAlone()
	{
		guide.onDeath(RecoveryPlan.builder().status(RecoveryPlan.Status.ASKING).build());
		when(client.getLocalPlayer()).thenReturn(mock(Player.class));
		tick += 6;
		varbits.put(VarbitID.GRAVESTONE_VISIBLE, 1);
		graveMarker = Tile.of(3200, 3200, 0).pack();
		guide.onTick();
		varbits.put(VarbitID.GRAVESTONE_VISIBLE, 0);
		guide.onTick();
		Map<String, Object> current = new HashMap<>();
		current.put("id", sent.get(sent.size() - 1).getData().get("id"));
		current.put("set", true);
		current.put("target", Collections.singletonList(new WorldPoint(1, 1, 0)));
		answer("currentTarget", current);
		assertTrue(sent.stream().noneMatch(m -> "clear".equals(m.getName())));
	}

	@Test
	public void aRouteThatEndsJustShortStillCounts()
	{
		RecoveryPlan asking = RecoveryPlan.builder().status(RecoveryPlan.Status.ASKING)
			.spot(com.deathcost.engine.RecoverySpot.graveAt(Tile.of(1440, 9656, 0), "Blue Moon lobby", false)).build();
		Map<String, Object> near = new HashMap<>();
		near.put("reached", false);
		near.put("closest", new WorldPoint(1440, 9650, 0));
		near.put("reason", "SEARCH_EXHAUSTED");
		RecoveryPlan p = RecoveryPlanner.fromResult(asking, near);
		assertEquals(RecoveryPlan.Status.ROUTE, p.getStatus());
		assertEquals(6, p.getTilesShort());
		Map<String, Object> far = new HashMap<>(near);
		far.put("closest", new WorldPoint(3221, 3218, 0));
		RecoveryPlan q = RecoveryPlanner.fromResult(asking, far);
		assertEquals(RecoveryPlan.Status.NO_ROUTE, q.getStatus());
		assertTrue(q.getReason().contains("no way in"));
	}

	@Test
	public void fallsBackToTheOutsideEntrance()
	{
		Places.Target moon = place("blue moon");
		planner.plan(at(moon), moon, 1);
		PluginMessage first = sent.get(0);
		Map<String, Object> fail = new HashMap<>();
		fail.put("id", first.getData().get("id"));
		fail.put("reached", false);
		fail.put("reason", "SEARCH_EXHAUSTED");
		answer("result", fail);
		PluginMessage second = sent.get(1);
		assertEquals(new WorldPoint(1436, 3128, 0), second.getData().get("target"));
		Map<String, Object> ok = new HashMap<>();
		ok.put("id", second.getData().get("id"));
		ok.put("reached", true);
		ok.put("cost", 200);
		Map<String, Object> tele = new HashMap<>();
		tele.put("displayInfo", "Mastering Mixology Minigame Teleport");
		ok.put("transports", Collections.singletonList(tele));
		answer("result", ok);
		RecoveryPlan p = planner.plan(at(moon), moon, 1);
		assertEquals(RecoveryPlan.Status.NO_ROUTE, p.getStatus());
		assertEquals("Mastering Mixology Minigame Teleport", p.getSteps().get(0).getText());
		assertTrue(p.getReason().startsWith("This gets you to the Cam Torum entrance."));
	}

	@Test
	public void parsesPackedTargetsAndObstacleNames()
	{
		int packed = 3200 | 3201 << 15 | 1 << 30;
		assertEquals(new HashSet<>(Collections.singletonList(Tile.of(3200, 3201, 1))),
			ShortestPath.targetTiles(Collections.singletonList(packed)));
		assertEquals("Pass through entrance", ShortestPath.objectText("Pass-through Entrance 51376"));
	}
}
