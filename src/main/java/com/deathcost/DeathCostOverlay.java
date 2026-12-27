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

import com.deathcost.engine.CostLine;
import com.deathcost.engine.DeathEstimate;
import com.deathcost.engine.LocationKind;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;
import net.runelite.client.util.QuantityFormatter;

class DeathCostOverlay extends OverlayPanel
{
	private static final Color FREE = new Color(0x5BD15B);
	private static final Color CHEAP = new Color(0xF2D249);
	private static final Color COSTLY = new Color(0xF2994A);
	private static final Color HUGE = new Color(0xFF4D4D);
	private static final Color DIM = new Color(0xB0B0B0);

	private final DeathCostPlugin plugin;
	private final DeathCostConfig config;

	@Inject
	DeathCostOverlay(DeathCostPlugin plugin, DeathCostConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		panelComponent.setPreferredSize(new Dimension(190, 0));
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		EstimateSet set = plugin.getCurrent();
		if (!config.showOverlay() || set == null)
		{
			return null;
		}
		DeathEstimate e = set.getMain();
		if (config.hideWhenSafe() && e.getTotalCost() == 0 && set.getKilledByMonster() == null)
		{
			return null;
		}

		panelComponent.getChildren().add(TitleComponent.builder().text("Death cost here").build());
		panelComponent.getChildren().add(LineComponent.builder().left(e.getContext()).leftColor(DIM).build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left(e.isPvp() ? "If a player kills you" : "Real cost")
			.right(coins(e))
			.rightColor(colour(e.getTotalCost()))
			.build());

		if (config.showBreakdown())
		{
			for (CostLine l : e.getBreakdown())
			{
				panelComponent.getChildren().add(LineComponent.builder()
					.left("  " + l.getLabel())
					.leftColor(DIM)
					.right((l.isEstimate() ? "~" : "") + QuantityFormatter.quantityToStackSize(l.getCoins()))
					.rightColor(DIM)
					.build());
			}
		}

		DeathEstimate monster = set.getKilledByMonster();
		if (monster != null)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("If a monster kills you")
				.right(coins(monster))
				.rightColor(colour(monster.getTotalCost()))
				.build());
		}

		if (config.showAlternatives() && e.getKind() != LocationKind.SAFE)
		{
			for (CostLine l : e.getAlternatives())
			{
				panelComponent.getChildren().add(LineComponent.builder()
					.left(l.getLabel())
					.leftColor(DIM)
					.right((l.isEstimate() ? "~" : "") + QuantityFormatter.quantityToStackSize(l.getCoins()))
					.rightColor(DIM)
					.build());
			}
		}

		DeathEstimate other = set.getOtherProtectItem();
		if (config.showProtectItem() && other != null && other.getTotalCost() != e.getTotalCost())
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left(set.getScenario().isProtectItem() ? "Without Protect Item" : "With Protect Item")
				.right(coins(other))
				.rightColor(colour(other.getTotalCost()))
				.build());
		}

		if (e.isEstimate())
		{
			panelComponent.getChildren().add(LineComponent.builder().left("~ = estimate (see panel)").leftColor(DIM).build());
		}
		return super.render(graphics);
	}

	static String coins(DeathEstimate e)
	{
		return (e.isEstimate() ? "~" : "") + QuantityFormatter.quantityToStackSize(e.getTotalCost());
	}

	static Color colour(long coins)
	{
		if (coins <= 0)
		{
			return FREE;
		}
		if (coins < 100_000)
		{
			return CHEAP;
		}
		if (coins < 1_000_000)
		{
			return COSTLY;
		}
		return HUGE;
	}
}
