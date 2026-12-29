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

import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.Tile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

/**
 * Talks to the Shortest Path plugin (Skretzo/shortest-path) through its PluginMessage API, as documented in its
 * docs/Cross-plugin-communication.md (commit ede6ea3): {@code query} finds a route without showing it and answers with
 * {@code result}; {@code path} shows a route; {@code getTarget} answers with {@code currentTarget}; {@code clear}
 * removes the route. Plugin Hub plugins can't share classes, so everything is JDK and RuneLite types.
 */
@Singleton
class ShortestPath
{
	static final String NAMESPACE = "shortestpath";
	private static final String PLUGIN_NAME = "Shortest Path";
	private static final String ID_PREFIX = "death-cost:";

	private final EventBus eventBus;
	private final PluginManager pluginManager;
	private final Map<String, Consumer<Map<String, Object>>> pending = new HashMap<>();
	private int nextId;

	@Inject
	ShortestPath(EventBus eventBus, PluginManager pluginManager)
	{
		this.eventBus = eventBus;
		this.pluginManager = pluginManager;
	}

	/** Whether Shortest Path is installed and turned on. */
	boolean available()
	{
		for (Plugin p : pluginManager.getPlugins())
		{
			PluginDescriptor d = p.getClass().getAnnotation(PluginDescriptor.class);
			if (d != null && PLUGIN_NAME.equals(d.name()) && pluginManager.isPluginEnabled(p))
			{
				return true;
			}
		}
		return false;
	}

	/** Find a route from {@code start} to the quickest of {@code targets}; {@code onResult} gets the result map. */
	synchronized void query(Tile start, List<Tile> targets, Consumer<Map<String, Object>> onResult)
	{
		String id = ID_PREFIX + (nextId++);
		pending.put(id, onResult);
		Map<String, Object> data = new HashMap<>();
		data.put("id", id);
		data.put("start", point(start));
		data.put("target", points(targets));
		eventBus.post(new PluginMessage(NAMESPACE, "query", data));
	}

	/** Forget queries still waiting (their answers are then ignored). */
	synchronized void cancelQueries()
	{
		pending.clear();
	}

	/** Show a route from where the player stands to the quickest of {@code targets}. */
	void show(List<Tile> targets)
	{
		Map<String, Object> data = new HashMap<>();
		data.put("target", points(targets));
		eventBus.post(new PluginMessage(NAMESPACE, "path", data));
	}

	/** Ask what the shown route leads to; {@code onAnswer} gets the currentTarget map. */
	synchronized void currentTarget(Consumer<Map<String, Object>> onAnswer)
	{
		String id = ID_PREFIX + (nextId++);
		pending.put(id, onAnswer);
		Map<String, Object> data = new HashMap<>();
		data.put("id", id);
		eventBus.post(new PluginMessage(NAMESPACE, "getTarget", data));
	}

	void clear()
	{
		eventBus.post(new PluginMessage(NAMESPACE, "clear", new HashMap<>()));
	}

	/** Route a message from Shortest Path to whoever asked. */
	void onMessage(PluginMessage message)
	{
		if (!NAMESPACE.equals(message.getNamespace())
			|| !("result".equals(message.getName()) || "currentTarget".equals(message.getName())))
		{
			return;
		}
		Map<String, Object> data = message.getData();
		Object id = data == null ? null : data.get("id");
		if (!(id instanceof String) || !((String) id).startsWith(ID_PREFIX))
		{
			return;
		}
		Consumer<Map<String, Object>> callback;
		synchronized (this)
		{
			callback = pending.remove(id);
		}
		if (callback != null)
		{
			callback.accept(data);
		}
	}

	/** The steps of a {@code result}'s transports list, in route order, with consecutive repeats merged. */
	static List<RecoveryPlan.Step> steps(Object transports)
	{
		List<RecoveryPlan.Step> steps = new ArrayList<>();
		if (!(transports instanceof Collection))
		{
			return steps;
		}
		for (Object o : (Collection<?>) transports)
		{
			if (!(o instanceof Map))
			{
				continue;
			}
			Map<?, ?> t = (Map<?, ?>) o;
			String display = text(t.get("displayInfo"));
			RecoveryPlan.Step step;
			if (!display.isEmpty())
			{
				step = new RecoveryPlan.Step(RecoveryPlan.StepKind.TRAVEL, display);
			}
			else
			{
				String object = objectText(text(t.get("objectInfo")));
				if (object.isEmpty())
				{
					continue;
				}
				step = new RecoveryPlan.Step(RecoveryPlan.StepKind.OBSTACLE, object);
			}
			if (steps.isEmpty() || !steps.get(steps.size() - 1).equals(step))
			{
				steps.add(step);
			}
		}
		return steps;
	}

	/** "Climb-down Ladder 16680" -> "Climb down ladder". */
	static String objectText(String objectInfo)
	{
		String s = objectInfo.replaceAll("\\s+\\d+$", "").replace('-', ' ').trim();
		if (s.isEmpty())
		{
			return s;
		}
		s = s.toLowerCase(java.util.Locale.ROOT);
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	/** The tiles of a currentTarget's target list (plain points or target maps). */
	static Set<Tile> targetTiles(Object target)
	{
		Set<Tile> out = new LinkedHashSet<>();
		if (target instanceof Collection)
		{
			for (Object o : (Collection<?>) target)
			{
				Tile t = tile(o instanceof Map ? ((Map<?, ?>) o).get("point") : o);
				if (t != null)
				{
					out.add(t);
				}
			}
		}
		else
		{
			Tile t = tile(target);
			if (t != null)
			{
				out.add(t);
			}
		}
		return out;
	}

	private static Tile tile(Object o)
	{
		if (o instanceof WorldPoint)
		{
			WorldPoint p = (WorldPoint) o;
			return Tile.of(p.getX(), p.getY(), p.getPlane());
		}
		if (o instanceof Integer)
		{
			// Shortest Path's packed points (WorldPointUtil): x | y << 15 | plane << 30
			int v = (Integer) o;
			return Tile.of(v & 0x7FFF, (v >> 15) & 0x7FFF, (v >> 30) & 0x3);
		}
		return null;
	}

	private static String text(Object o)
	{
		return o == null ? "" : o.toString().trim();
	}

	static WorldPoint point(Tile t)
	{
		return new WorldPoint(t.getX(), t.getY(), t.getPlane());
	}

	private static Object points(List<Tile> tiles)
	{
		if (tiles.size() == 1)
		{
			return point(tiles.get(0));
		}
		Set<WorldPoint> set = new LinkedHashSet<>();
		for (Tile t : tiles)
		{
			set.add(point(t));
		}
		return set;
	}
}
