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
import com.deathcost.engine.Fate;
import com.deathcost.engine.ItemOutcome;
import java.awt.BorderLayout;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.QuantityFormatter;

/**
 * Side panel: every item's fate, the breakdown and the notes behind the overlay's number.
 */
class DeathCostPanel extends PluginPanel
{
	private final JLabel body = new JLabel();

	DeathCostPanel()
	{
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		body.setBorder(new EmptyBorder(4, 4, 4, 4));
		body.setVerticalAlignment(JLabel.TOP);
		add(body, BorderLayout.NORTH);
		body.setText(html("<p>Log in to see what dying here costs.</p>"));
	}

	/** Call on the Swing thread. */
	void update(EstimateSet set, boolean deadman)
	{
		if (set == null)
		{
			return;
		}
		StringBuilder sb = new StringBuilder();
		if (deadman)
		{
			sb.append("<p style='color:#ff6666'>Deadman and seasonal worlds have their own death rules, which this "
				+ "plugin doesn't model. These numbers are for normal worlds.</p>");
		}
		DeathEstimate e = set.getMain();
		sb.append("<h3 style='margin:0'>").append(esc(e.getContext())).append("</h3>");
		section(sb, e.isPvp() ? "If a player kills you" : "Real cost", e);
		if (set.getKilledByMonster() != null)
		{
			section(sb, "If a monster kills you", set.getKilledByMonster());
		}
		if (set.getOtherProtectItem() != null)
		{
			DeathEstimate o = set.getOtherProtectItem();
			sb.append("<p><b>").append(set.getScenario().isProtectItem() ? "Without" : "With")
				.append(" Protect Item:</b> ").append(DeathCostOverlay.coins(o)).append("</p>");
		}

		sb.append("<p><b>Items</b> (").append(e.getKeptSlots()).append(" kept slots)</p><table width='100%'>");
		for (ItemOutcome o : e.getItems())
		{
			sb.append("<tr><td>").append(esc(o.getName()));
			if (o.getQuantity() > 1)
			{
				sb.append(" x").append(QuantityFormatter.quantityToStackSize(o.getQuantity()));
			}
			sb.append("<br><span style='color:").append(fateColour(o.getFate())).append("'>")
				.append(o.getFate().getLabel()).append("</span></td><td align='right'>")
				.append(QuantityFormatter.quantityToStackSize(o.getValue()))
				.append(o.getCost() > 0 ? "<br>-" + QuantityFormatter.quantityToStackSize(o.getCost()) : "")
				.append("</td></tr>");
		}
		sb.append("</table>");

		if (!e.getNotes().isEmpty())
		{
			sb.append("<p><b>Notes</b></p><ul style='margin-left:12px'>");
			for (String n : e.getNotes())
			{
				sb.append("<li>").append(esc(n)).append("</li>");
			}
			sb.append("</ul>");
		}
		sb.append("<p style='color:#999999'>Fees and rules: OSRS Wiki, read 2026-12-27. Prices: RuneLite's GE prices.</p>");
		body.setText(html(sb.toString()));
	}

	private static void section(StringBuilder sb, String title, DeathEstimate e)
	{
		sb.append("<p><b>").append(title).append(": ").append(DeathCostOverlay.coins(e)).append("</b></p>");
		for (CostLine l : e.getBreakdown())
		{
			line(sb, l);
		}
		for (CostLine l : e.getAlternatives())
		{
			sb.append("<div style='color:#999999'>");
			line(sb, l);
			sb.append("</div>");
		}
	}

	private static void line(StringBuilder sb, CostLine l)
	{
		sb.append("&nbsp;&nbsp;").append(esc(l.getLabel())).append(": ")
			.append(l.isEstimate() ? "~" : "").append(QuantityFormatter.quantityToStackSize(l.getCoins())).append("<br>");
	}

	private static String fateColour(Fate f)
	{
		switch (f)
		{
			case KEPT:
			case ALWAYS_KEPT:
				return "#5bd15b";
			case GRAVE:
			case GROUND:
			case DEATHBANK:
				return "#f2d249";
			default:
				return "#ff6666";
		}
	}

	private static String html(String inner)
	{
		return "<html><body style='width:" + (PluginPanel.PANEL_WIDTH - 20) + "px'>" + inner + "</body></html>";
	}

	private static String esc(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
