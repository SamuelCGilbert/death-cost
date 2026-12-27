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
import com.deathcost.engine.DeathCostEngine;
import com.deathcost.engine.DeathEstimate;
import com.deathcost.engine.Fate;
import com.deathcost.engine.ItemOutcome;
import com.deathcost.engine.Location;
import com.deathcost.engine.LocationKind;
import com.deathcost.engine.Places;
import com.deathcost.engine.SpecialCase;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GridLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

/**
 * Side panel: a boss/place search to simulate a death there (e.g. while gearing up at the GE), then a compact
 * summary like the overlay, what happens to the items by group, the special cases, and notes.
 */
class DeathCostPanel extends PluginPanel
{
	private static final int MAX_RESULTS = 8;
	private static final int MAX_NAMES = 6;
	/** Swing's HTML renderer draws CSS px about a third larger, so this fills the panel's 205 usable pixels. */
	private static final int TEXT_WIDTH = 150;

	private final IconTextField search = new IconTextField();
	private final JPanel results = new JPanel(new GridLayout(0, 1, 0, 1));
	private final JPanel simBar = new JPanel(new BorderLayout(4, 0));
	private final JLabel simLabel = new JLabel();
	private final JLabel body = new JLabel();
	private final Consumer<Places.Target> onSimulate;
	private List<Places.Target> shown = Collections.emptyList();

	/** {@code onSimulate} gets the picked place, or null for "back to where I stand". Runs on the Swing thread. */
	DeathCostPanel(Consumer<Places.Target> onSimulate)
	{
		this.onSimulate = onSimulate;
		setLayout(new BorderLayout(0, 6));
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel header = new JPanel(new BorderLayout(0, 4));
		header.setBackground(ColorScheme.DARK_GRAY_COLOR);
		search.setIcon(IconTextField.Icon.SEARCH);
		search.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		search.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		search.setToolTipText("Search a boss or place to see what dying there would cost with what you carry now");
		search.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				refreshResults();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				refreshResults();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				refreshResults();
			}
		});
		search.addKeyListener(new KeyAdapter()
		{
			@Override
			public void keyPressed(KeyEvent e)
			{
				if (e.getKeyCode() == KeyEvent.VK_ENTER && !shown.isEmpty())
				{
					pick(shown.get(0));
				}
				else if (e.getKeyCode() == KeyEvent.VK_ESCAPE)
				{
					search.setText("");
				}
			}
		});
		search.addClearListener(this::refreshResults);
		header.add(search, BorderLayout.NORTH);

		results.setBackground(ColorScheme.DARK_GRAY_COLOR);
		header.add(results, BorderLayout.CENTER);

		simBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		simBar.setBorder(new EmptyBorder(4, 6, 4, 4));
		simLabel.setForeground(Color.WHITE);
		simBar.add(simLabel, BorderLayout.CENTER);
		JButton back = new JButton("Here");
		back.setToolTipText("Stop simulating and show the cost where you stand");
		back.setFocusable(false);
		back.addActionListener(e -> onSimulate.accept(null));
		simBar.add(back, BorderLayout.EAST);
		simBar.setVisible(false);
		header.add(simBar, BorderLayout.SOUTH);

		add(header, BorderLayout.NORTH);

		body.setVerticalAlignment(JLabel.TOP);
		body.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		add(body, BorderLayout.CENTER);
		body.setText(html("<p>Log in to see what dying here costs.</p>"));
	}

	private void refreshResults()
	{
		results.removeAll();
		shown = Places.search(search.getText(), MAX_RESULTS);
		for (Places.Target t : shown)
		{
			results.add(resultRow(t));
		}
		if (shown.isEmpty() && !search.getText().trim().isEmpty())
		{
			JLabel none = new JLabel(html("<span style='color:#999999'>No match. Bosses not listed are normal grave "
				+ "deaths: pick \"Slayer task (anywhere else)\".</span>"));
			none.setBorder(new EmptyBorder(2, 4, 2, 4));
			results.add(none);
		}
		results.revalidate();
		results.repaint();
	}

	private JLabel resultRow(Places.Target t)
	{
		JLabel row = new JLabel(html("<b>" + esc(t.getLabel()) + "</b> <span style='color:#999999'>"
			+ esc(describe(t)) + "</span>"));
		row.setOpaque(true);
		row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		row.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		row.setBorder(new EmptyBorder(3, 6, 3, 6));
		row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		row.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				pick(t);
			}

			@Override
			public void mouseEntered(MouseEvent e)
			{
				row.setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				row.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			}
		});
		return row;
	}

	private void pick(Places.Target t)
	{
		search.setText("");
		onSimulate.accept(t);
	}

	/** One-line rule summary for a search result. */
	static String describe(Places.Target t)
	{
		Location l = t.getLocation();
		if (t.getWildernessLevel() > 0 || l.getKind() == LocationKind.ALWAYS_PVP)
		{
			return l.getKind() == LocationKind.ALWAYS_PVP ? "PvP, any death" : "PvP";
		}
		switch (l.getKind())
		{
			case SAFE:
				return "safe";
			case RETRIEVAL:
				return l == Location.VOLCANIC_MINE ? "retrieval 150 numulite"
					: "retrieval " + DeathCostEngine.shortCoins(l.getRetrievalFee());
			case RETRIEVAL_TIERED:
				return "retrieval on a wipe";
			default:
				return l.getDiscount() != null ? "grave, learner discount" : "grave";
		}
	}

	/** Call on the Swing thread. {@code here} is set only while simulating, to show the cost where you stand. */
	void update(EstimateSet set, Places.Target simulating, EstimateSet here, boolean deadman)
	{
		simBar.setVisible(simulating != null);
		if (simulating != null)
		{
			simLabel.setText("Simulating: " + simulating.getLabel());
			simLabel.setToolTipText(simulating.getLabel());
		}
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
		// a simulated Wilderness death uses a stand-in level, so name the choice rather than that level
		String context = simulating != null && simulating.getWildernessLevel() > 0
			? simulating.getLabel() : set.getMain().getContext();
		summary(sb, set, context);
		if (here != null)
		{
			sb.append("<div style='color:#999999'>Where you stand: ").append(esc(here.getMain().getContext()))
				.append(", ").append(coins(here.getMain())).append("</div>");
		}
		items(sb, set.getMain());
		special(sb, set.getMain().getSpecialCases());
		notes(sb, set.getMain().getNotes());
		sb.append("<p style='color:#777777'>Rules: OSRS Wiki and the game's fee script, 2026-12-27. Prices: GE.</p>");
		body.setText(html(sb.toString()));
	}

	/** For tests. */
	String bodyText()
	{
		return body.getText();
	}

	private static void summary(StringBuilder sb, EstimateSet set, String context)
	{
		DeathEstimate e = set.getMain();
		sb.append("<div style='color:#ffffff'><b>").append(esc(context)).append("</b></div>");
		sb.append("<table width='100%' cellpadding='0' cellspacing='0'>");
		row(sb, "<b>" + (e.isPvp() ? "If a player kills you" : "Real cost") + "</b>",
			"<b style='font-size:110%'>" + coins(e) + "</b>", colour(e.getTotalCost()));
		for (CostLine l : e.getBreakdown())
		{
			dimRow(sb, l);
		}
		if (set.getKilledByMonster() != null)
		{
			DeathEstimate m = set.getKilledByMonster();
			row(sb, "If a monster kills you", coins(m), colour(m.getTotalCost()));
		}
		for (CostLine l : e.getAlternatives())
		{
			dimRow(sb, l);
		}
		DeathEstimate o = set.getOtherProtectItem();
		if (o != null)
		{
			row(sb, set.getScenario().isProtectItem() ? "Without Protect Item" : "With Protect Item",
				coins(o), colour(o.getTotalCost()));
		}
		sb.append("</table>");
	}

	private static void items(StringBuilder sb, DeathEstimate e)
	{
		if (e.getItems().isEmpty())
		{
			return;
		}
		Map<Fate, List<ItemOutcome>> groups = new EnumMap<>(Fate.class);
		for (ItemOutcome o : e.getItems())
		{
			groups.computeIfAbsent(o.getFate(), k -> new ArrayList<>()).add(o);
		}
		sb.append("<p style='margin-top:6px'><b>Your items</b> <span style='color:#999999'>(")
			.append(e.getKeptSlots()).append(" kept slots, ")
			.append(DeathCostEngine.shortCoins(e.getRiskedValue())).append(" at risk)</span></p>")
			.append("<table width='100%' cellpadding='0' cellspacing='0'>");
		for (Map.Entry<Fate, List<ItemOutcome>> g : groups.entrySet())
		{
			long value = 0;
			long cost = 0;
			int count = 0;
			List<String> names = new ArrayList<>();
			for (ItemOutcome o : g.getValue())
			{
				value += o.getValue();
				cost += o.getCost();
				count += o.getQuantity();
				names.add(o.getName() + (o.getQuantity() > 1 ? " x" + DeathCostEngine.shortCoins(o.getQuantity()) : ""));
			}
			// repairs and rebuys cost coins although the items have no GE value
			boolean showCost = g.getKey() == Fate.BROKEN || g.getKey() == Fate.MANGLED || g.getKey() == Fate.REBUY;
			long shownCoins = showCost ? cost : value;
			row(sb, g.getKey().getLabel() + " (" + count + ")", shownCoins == 0 ? ""
				: (showCost ? "-" : "") + DeathCostEngine.shortCoins(shownCoins), fateColour(g.getKey()));
			sb.append("<tr><td colspan='2' style='color:#999999; padding-bottom:3px'>")
				.append(esc(nameList(names))).append("</td></tr>");
		}
		sb.append("</table>");
	}

	private static void special(StringBuilder sb, List<SpecialCase> cases)
	{
		if (cases.isEmpty())
		{
			return;
		}
		sb.append("<p style='margin-top:6px'><b>Special cases</b></p>");
		for (SpecialCase c : cases)
		{
			sb.append("<p style='margin-top:3px'><span style='color:#f2994a'><b>").append(esc(c.getTitle()))
				.append("</b></span>: <span style='color:#cccccc'>").append(esc(nameList(c.getItems())))
				.append("</span><br><span style='color:#999999'>").append(esc(c.getDetail())).append("</span></p>");
		}
	}

	private static void notes(StringBuilder sb, List<String> notes)
	{
		if (notes.isEmpty())
		{
			return;
		}
		sb.append("<p style='margin-top:6px'><b>Notes</b></p>");
		for (String n : notes)
		{
			sb.append("<p style='color:#999999; margin-top:2px'>- ").append(esc(n)).append("</p>");
		}
	}

	private static String coins(DeathEstimate e)
	{
		return (e.isEstimate() ? "~" : "") + DeathCostEngine.shortCoins(e.getTotalCost());
	}

	private static String nameList(List<String> names)
	{
		if (names.size() <= MAX_NAMES)
		{
			return String.join(", ", names);
		}
		return String.join(", ", names.subList(0, MAX_NAMES)) + " +" + (names.size() - MAX_NAMES) + " more";
	}

	private static void row(StringBuilder sb, String left, String right, String colour)
	{
		sb.append("<tr><td>").append(left).append("</td><td align='right' style='color:").append(colour).append("'>")
			.append(right).append("</td></tr>");
	}

	private static void dimRow(StringBuilder sb, CostLine l)
	{
		sb.append("<tr><td style='color:#999999'>&nbsp;&nbsp;").append(esc(l.getLabel()))
			.append("</td><td align='right' style='color:#999999'>").append(l.isEstimate() ? "~" : "")
			.append(DeathCostEngine.shortCoins(l.getCoins())).append("</td></tr>");
	}

	private static String colour(long coins)
	{
		Color c = DeathCostOverlay.colour(coins);
		return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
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
		return "<html><body style='width:" + TEXT_WIDTH + "px'>" + inner + "</body></html>";
	}

	private static String esc(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
