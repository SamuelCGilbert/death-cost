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
import com.deathcost.engine.RecoveryPlans;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.Getter;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.events.GameTick;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "Death Cost",
	description = "The real coins a death costs right here: grave or Death's Office fees, boss retrieval fees, "
		+ "or the full Wilderness loss with repairs",
	tags = {"death", "grave", "risk", "deathbank", "wilderness", "pvp", "fee", "reclaim", "protect item"}
)
public class DeathCostPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private EventBus eventBus;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private DeathCostOverlay overlay;

	@Inject
	private DeathCostConfig config;

	@Inject
	private GameStateReader reader;

	@Inject
	private ItemManager itemManager;

	@Inject
	private ShortestPath shortestPath;

	@Inject
	private RecoveryPlanner planner;

	@Inject
	private GraveGuide guide;

	@Getter
	private volatile EstimateSet current;

	/** The place picked in the panel's search, or null for "where I stand". */
	private volatile Places.Target simulating;

	private DeathCostPanel panel;
	private NavigationButton navButton;
	private volatile PanelState lastPanel;

	@Provides
	DeathCostConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DeathCostConfig.class);
	}

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		panel = new DeathCostPanel(itemManager, this::simulate);
		panel.setOnStopGuide(() -> clientThread.invoke(() ->
		{
			guide.stop();
			lastPanel = null;
			refresh();
		}));
		planner.setOnUpdate(() ->
		{
			lastPanel = null;
			refresh();
		});
		navButton = NavigationButton.builder()
			.tooltip("Death Cost")
			.icon(icon())
			.priority(8)
			.panel(panel)
			.build();
		if (config.showPanel())
		{
			clientToolbar.addNavigation(navButton);
		}
		// tell other plugins (Loadout Lab) the estimate API is here
		eventBus.post(new PluginMessage(ApiCodec.NAMESPACE, ApiCodec.READY,
			Collections.singletonMap("version", ApiCodec.VERSION)));
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		clientToolbar.removeNavigation(navButton);
		current = null;
		simulating = null;
		lastPanel = null;
		planner.reset();
		planner.setBankNames(null);
	}

	/** From the panel (Swing thread): simulate a death at {@code target}, or null to go back to here. */
	private void simulate(Places.Target target)
	{
		simulating = target;
		lastPanel = null;
		clientThread.invoke(this::refresh);
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		guide.onTick();
		refresh();
	}

	/** The bank as last seen, so the recovery plan knows whether you have a spare teleport item. */
	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() != InventoryID.BANK)
		{
			return;
		}
		Set<String> names = new HashSet<>();
		for (Item item : event.getItemContainer().getItems())
		{
			if (item.getId() > 0 && item.getQuantity() > 0)
			{
				names.add(RecoveryPlans.baseName(itemManager.getItemComposition(item.getId()).getName()));
			}
		}
		planner.setBankNames(names);
		lastPanel = null;
	}

	/** Remember where the items are going, so the guide can lead back after the respawn. */
	@Subscribe
	public void onActorDeath(ActorDeath death)
	{
		if (death.getActor() != client.getLocalPlayer() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		EstimateSet here = EstimateSet.compute(reader.carriedItems(), reader.currentScenario(), null);
		guide.onDeath(planner.plan(here, null, 0));
	}

	/** Recompute on the client thread; the panel only redraws when something changed. */
	private void refresh()
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}
		List<DeathItem> items = reader.carriedItems();
		EstimateSet here = EstimateSet.compute(items, reader.currentScenario(), null);
		current = here;
		if (!config.showPanel())
		{
			return;
		}
		Places.Target target = simulating;
		EstimateSet shown = target == null ? here : EstimateSet.compute(items, reader.scenarioAt(target), null);
		RecoveryPlan plan = config.recoveryPlan() ? planner.plan(shown, target, items.hashCode()) : null;
		PanelState next = new PanelState(shown, target, target == null ? null : here, reader.isDeadman(), plan,
			guide.getGuidingTo());
		if (!next.equals(lastPanel))
		{
			lastPanel = next;
			SwingUtilities.invokeLater(() -> panel.update(next.shown, next.target, next.here, next.deadman, next.plan,
				next.guidingTo));
		}
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!DeathCostConfig.GROUP.equals(event.getGroup()) || !"showPanel".equals(event.getKey()))
		{
			return;
		}
		if (config.showPanel())
		{
			clientToolbar.addNavigation(navButton);
			lastPanel = null;
		}
		else
		{
			clientToolbar.removeNavigation(navButton);
		}
	}

	/**
	 * The estimate API for other plugins. See README.md, "For other plugins".
	 */
	@Subscribe
	public void onPluginMessage(PluginMessage message)
	{
		if (ShortestPath.NAMESPACE.equals(message.getNamespace()))
		{
			shortestPath.onMessage(message);
			return;
		}
		if (!ApiCodec.NAMESPACE.equals(message.getNamespace()))
		{
			return;
		}
		if (ApiCodec.PING.equals(message.getName()))
		{
			eventBus.post(new PluginMessage(ApiCodec.NAMESPACE, ApiCodec.READY,
				Collections.singletonMap("version", ApiCodec.VERSION)));
			return;
		}
		if (!ApiCodec.REQUEST.equals(message.getName()))
		{
			return;
		}
		Map<String, Object> data = message.getData();
		Object requestId = data.get("requestId");
		// "source" comes back as "target", like other plugins' PluginMessage contracts (e.g. DWMS)
		Object source = data.get("source");
		// item names and prices need the client thread; invoke() runs at once when already on it
		clientThread.invoke(() ->
		{
			Map<String, Object> reply;
			try
			{
				List<int[]> ids = ApiCodec.items(data.get("items"));
				List<DeathItem> items = data.containsKey("items") ? reader.priced(ids) : reader.carriedItems();
				DeathScenario scenario = ApiCodec.scenario(data, reader.currentScenario());
				if (!data.containsKey("killCount"))
				{
					// the kill count must match the requested place, not where the player stands
					scenario = scenario.toBuilder().killCount(reader.killCount(scenario.getLocation())).build();
				}
				EstimateSet set = EstimateSet.compute(items, scenario, ApiCodec.killedByPlayer(data));
				reply = ApiCodec.reply(requestId, source, set);
			}
			catch (RuntimeException e)
			{
				log.debug("Death Cost estimate request failed", e);
				reply = ApiCodec.error(requestId, source, e.getMessage());
			}
			eventBus.post(new PluginMessage(ApiCodec.NAMESPACE, ApiCodec.REPLY, reply));
		});
	}

	// Prices, prayer state and warnings can change even when the total stays the same.
	@Value
	private static class PanelState
	{
		EstimateSet shown;
		Places.Target target;
		EstimateSet here;
		boolean deadman;
		RecoveryPlan plan;
		String guidingTo;
	}

	/** A small gravestone, drawn so the plugin ships no binary files. */
	private static BufferedImage icon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(0x9A9A9A));
		g.fillRoundRect(3, 1, 10, 16, 9, 9);
		g.setColor(new Color(0x3A3A3A));
		g.fillRect(7, 4, 2, 8);
		g.fillRect(5, 6, 6, 2);
		g.dispose();
		return img;
	}
}
