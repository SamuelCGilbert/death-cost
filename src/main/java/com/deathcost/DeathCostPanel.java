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
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.Fate;
import com.deathcost.engine.ItemOutcome;
import com.deathcost.engine.Location;
import com.deathcost.engine.LocationKind;
import com.deathcost.engine.Places;
import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.RecoverySpot;
import com.deathcost.engine.SpecialCase;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;

/** The search stays mounted while changes to the player's gear refresh the estimate. */
class DeathCostPanel extends PluginPanel
{
	static final Color MUTED = new Color(0xBEBEBE);
	private static final Color WARNING = new Color(0xFFAD61);
	private static final Color LOSS = new Color(0xFF7979);
	private static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	private static final int BODY_WIDTH = PANEL_WIDTH - 20;
	private static final int CARD_WIDTH = BODY_WIDTH - 16;

	private final ItemManager itemManager;
	private final Consumer<Places.Target> onSimulate;
	private final JPanel body = column(9);
	private boolean expanded;
	private Runnable onStopGuide = () -> { };

	DeathCostPanel(ItemManager itemManager, Consumer<Places.Target> onSimulate)
	{
		this.itemManager = itemManager;
		this.onSimulate = onSimulate;
		setLayout(new BorderLayout(0, 8));
		setBorder(new EmptyBorder(9, 10, 10, 10));
		add(new PlaceSearch(this, onSimulate), BorderLayout.NORTH);
		add(body, BorderLayout.CENTER);
		body.add(center(label("Log in to see your death cost", 13, MUTED)));
	}

	/** Call on the Swing thread. The live cost is also available while previewing a place. */
	void update(EstimateSet set, Places.Target target, EstimateSet here, boolean deadman)
	{
		update(set, target, here, deadman, null, null);
	}

	/** Stops the after-death route; set by the plugin. */
	void setOnStopGuide(Runnable onStopGuide)
	{
		this.onStopGuide = onStopGuide;
	}

	/**
	 * Call on the Swing thread. {@code plan} is the recovery plan (null when turned off); {@code guidingTo} names
	 * what Shortest Path is leading to after a death, or null.
	 */
	void update(EstimateSet set, Places.Target target, EstimateSet here, boolean deadman, RecoveryPlan plan,
		String guidingTo)
	{
		body.removeAll();
		if (guidingTo != null)
		{
			body.add(guiding(guidingTo));
		}
		if (deadman)
		{
			body.add(wrap("Deadman and seasonal rules unavailable. Showing normal world costs.", LOSS));
		}
		if (target != null)
		{
			JButton back = button("\u2190  Back to here" + (here == null ? "" : "    " + coins(here.getMain())));
			back.setToolTipText(here == null ? "Show my location" : here.getMain().getContext() + " - " + exact(here.getMain()));
			back.addActionListener(e -> onSimulate.accept(null));
			body.add(back);
		}
		DeathEstimate main = set.getMain();
		body.add(summary(set, target));
		if (set.getOtherProtectItem() != null)
		{
			body.add(prayer(set));
		}
		items(main);
		if (plan != null)
		{
			body.add(recovery(plan, guidingTo != null && target == null));
		}
		JButton details = button(expanded ? "-  Hide details" : "+  Rules and notes");
		details.addActionListener(e ->
		{
			expanded = !expanded;
			update(set, target, here, deadman, plan, guidingTo);
		});
		body.add(details);
		if (expanded)
		{
			for (SpecialCase special : main.getSpecialCases())
			{
				JPanel section = column(3);
				section.add(title(special.getTitle(), 14));
				section.add(wrap(String.join(", ", special.getItems()), WARNING));
				section.add(wrap(special.getDetail(), MUTED));
				body.add(section);
			}
			for (String note : main.getNotes())
			{
				body.add(wrap(note, MUTED));
			}
			body.add(wrap("OSRS Wiki and game fee script, 2026-12-27. GE prices.", MUTED));
		}
		revalidate();
		repaint();
	}

	private JPanel guiding(String to)
	{
		JPanel card = new JPanel(new BorderLayout(6, 0));
		card.setOpaque(false);
		card.setBorder(BorderFactory.createCompoundBorder(
			new MatteBorder(0, 3, 0, 0, ColorScheme.GRAND_EXCHANGE_PRICE), new EmptyBorder(0, 7, 0, 0)));
		JButton stop = button("Stop");
		stop.setBorder(BorderFactory.createCompoundBorder(
			new MatteBorder(1, 1, 1, 1, ColorScheme.MEDIUM_GRAY_COLOR), stop.getBorder()));
		stop.setToolTipText("Stop the route");
		stop.addActionListener(e -> onStopGuide.run());
		card.add(stop, BorderLayout.EAST);
		card.add(wrap("Shortest Path is leading you to " + to + ".", Color.WHITE,
			BODY_WIDTH - 16 - stop.getPreferredSize().width));
		return card;
	}

	private static JPanel recovery(RecoveryPlan plan, boolean guiding)
	{
		JPanel card = column(7);
		card.setOpaque(true);
		card.setBackground(CARD);
		card.setBorder(new EmptyBorder(8, 8, 8, 8));
		boolean routed = plan.getStatus() == RecoveryPlan.Status.ROUTE;
		JPanel header = new JPanel(new BorderLayout());
		header.setOpaque(false);
		header.add(title(guiding ? "If you die again" : "Recovery plan", 15));
		if (routed && plan.minutes() > 0)
		{
			header.add(label("~" + plan.minutes() + " min", 13, MUTED), BorderLayout.EAST);
		}
		card.add(header);
		RecoverySpot spot = plan.getSpot();
		if (spot != null)
		{
			String name = spot.isRetrieval() ? "Retrieve from" : "Grave";
			if (spot.getKind() == RecoverySpot.Kind.GRAVE_OUTSIDE && !spot.getWhere().startsWith("Outside "))
			{
				name = "Grave outside";
			}
			else if (spot.getKind() == RecoverySpot.Kind.RESPAWN_BESIDE_GRAVE)
			{
				name = "Respawn";
			}
			card.add(place(name, spot.getWhere(), spot.isExact() ? "Exact" : "Approx."));
		}
		if (plan.getRespawn() != null)
		{
			card.add(place("Respawn", plan.getRespawn().getDisplayName(), plan.isRespawnAssumed() ? "Assumed" : ""));
		}
		if (routed || plan.getStatus() == RecoveryPlan.Status.NO_ROUTE)
		{
			card.add(route(plan));
		}
		else
		{
			String status = recoveryStatus(plan);
			if (status != null)
			{
				JTextArea message = wrap(status, MUTED, CARD_WIDTH);
				message.setToolTipText(plan.getReason());
				card.add(message);
			}
		}
		for (String note : plan.getNotes())
		{
			card.add(wrap(note, WARNING, CARD_WIDTH));
		}
		return card;
	}

	private static JPanel place(String name, String where, String certainty)
	{
		JPanel place = new JPanel(new BorderLayout());
		place.setOpaque(false);
		place.add(label(name, 14, MUTED));
		place.add(label(certainty, 14, MUTED), BorderLayout.EAST);
		place.add(wrap(where, Color.WHITE, CARD_WIDTH), BorderLayout.SOUTH);
		return place;
	}

	private static String recoveryStatus(RecoveryPlan plan)
	{
		switch (plan.getStatus())
		{
			case NOTHING_TO_RECOVER:
				return "Nothing to recover.";
			case BESIDE_GRAVE:
				// The respawn description already says it's next to the grave.
				return plan.getSpot() == null ? "You respawn by your grave." : null;
			case NO_SPOT:
				return "Exact location unknown.";
			case ASKING:
				return "Finding a route...";
			case NO_SHORTEST_PATH:
				return "Install or turn on the Shortest Path plugin.";
			default:
				return null;
		}
	}

	private static JPanel route(RecoveryPlan plan)
	{
		JPanel route = column(4);
		route.setBorder(BorderFactory.createCompoundBorder(
			new MatteBorder(1, 0, 0, 0, ColorScheme.MEDIUM_GRAY_COLOR), new EmptyBorder(6, 0, 0, 0)));
		boolean partial = plan.getStatus() == RecoveryPlan.Status.NO_ROUTE;
		if (partial && !plan.getSteps().isEmpty())
		{
			route.add(label("Partial route", 14, WARNING));
		}
		int number = 0;
		for (RecoveryPlan.Step step : plan.getSteps())
		{
			if (!partial && step.getKind() == RecoveryPlan.StepKind.OBSTACLE)
			{
				continue;
			}
			JPanel row = new JPanel(new BorderLayout(6, 0));
			row.setOpaque(false);
			JLabel index = label(++number + ".", 14, ColorScheme.GRAND_EXCHANGE_ALCH);
			index.setVerticalAlignment(JLabel.TOP);
			row.add(index, BorderLayout.WEST);
			int width = CARD_WIDTH - 6 - index.getPreferredSize().width;
			JPanel directions = column(1);
			directions.add(wrap(step.getText(), Color.WHITE, width));
			if (step.getLostItem() != null)
			{
				Boolean spare = step.getSpareInBank();
				directions.add(wrap(bankAdvice(spare),
					Boolean.FALSE.equals(spare) ? LOSS : WARNING, width));
			}
			row.add(directions);
			route.add(row);
		}
		if (partial)
		{
			route.add(wrap(plan.getReason() == null ? "No complete route found." : plan.getReason(), WARNING, CARD_WIDTH));
			return route;
		}
		if (number == 0)
		{
			route.add(wrap("On foot", Color.WHITE, CARD_WIDTH));
		}
		int tiles = plan.getTilesShort();
		if (tiles > 0)
		{
			route.add(wrap("Gets you within " + tiles + (tiles == 1 ? " tile." : " tiles."), WARNING, CARD_WIDTH));
		}
		return route;
	}

	private static String bankAdvice(Boolean spare)
	{
		if (spare == null)
		{
			return "You respawn without it.\nOpen your bank once to check for a spare.";
		}
		return spare ? "You respawn without it.\nGrab your banked spare."
			: "You won't keep it. No spare.\nBank it before the fight.";
	}

	private static JPanel summary(EstimateSet set, Places.Target target)
	{
		DeathScenario s = set.getScenario();
		DeathEstimate main = set.getMain();
		DeathEstimate monster = set.getKilledByMonster();
		JPanel card = column(3);
		card.setOpaque(true);
		card.setBackground(CARD);
		card.setBorder(new EmptyBorder(10, 8, 10, 8));
		String place = target != null ? PlaceSearch.name(target) : s.getLocation().getDisplayName();
		if (target == null && s.getLocation() == Location.DEFAULT)
		{
			place = s.getWildernessLevel() > 0 ? "Wilderness level " + s.getWildernessLevel()
				: main.isPvp() ? "PvP world" : "Death cost here";
		}
		JLabel heading = center(placeTitle(place, 16));
		heading.setToolTipText(target == null ? main.getContext() : target.getLabel());
		card.add(heading);
		List<CostLine> paid = main.getBreakdown().stream()
			.filter(line -> line.getCoins() > 0).collect(Collectors.toList());
		if (monster == null)
		{
			card.add(amount(main, 30, true));
			if (main.isPvp() || main.getKind() == LocationKind.SAFE)
			{
				card.add(center(label(main.isPvp() ? "Any death is PvP" : "Safe death", 14, MUTED)));
			}
			else if (paid.size() < 2 && !main.getBreakdown().isEmpty())
			{
				CostLine fee = paid.isEmpty() ? main.getBreakdown().get(0) : paid.get(0);
				JLabel context = center(label(fee.getCompactLabel(), 14, MUTED));
				context.setToolTipText(fee.getLabel());
				card.add(context);
			}
		}
		else
		{
			JPanel pair = pair();
			pair.add(killer("Player", main));
			pair.add(killer("Monster", monster));
			card.add(pair);
		}
		addWarningsAndDiscount(card, set);
		if (paid.size() > 1)
		{
			paid.forEach(line -> card.add(costRow(line)));
		}
		for (CostLine line : main.getAlternatives())
		{
			card.add(costRow(line));
		}
		return card;
	}

	private static void addWarningsAndDiscount(JPanel card, EstimateSet set)
	{
		DeathScenario s = set.getScenario();
		DeathEstimate main = set.getMain();
		DeathEstimate monster = set.getKilledByMonster();
		if (main.getItems().stream().anyMatch(item -> item.getFate() == Fate.DESTROYED))
		{
			card.add(center(label("Unpriced items lost", 14, LOSS)));
		}
		if (main.isEstimate() || (monster != null && monster.isEstimate()))
		{
			card.add(center(label("~ Estimated cost", 13, WARNING)));
		}
		if (s.isHighRisk() || s.isSkulled())
		{
			card.add(center(label(s.isHighRisk() ? "High-risk world" : "Skulled", 13, WARNING)));
		}
		Location.Discount discount = s.getLocation().getDiscount();
		Integer count = s.getKillCount();
		if (!main.isPvp() && !s.getAccountType().isUltimate())
		{
			if (count == null && (discount != null || s.getLocation() == Location.ZULRAH) && main.getTotalCost() > 0)
			{
				card.add(center(label("Count unknown - full fee", 13, WARNING)));
			}
			else if (discount != null && count != null && count < discount.getThreshold())
			{
				String progress = count + "/" + discount.getThreshold();
				JLabel learner = center(label(discount.getPercentOff() + "% off  (" + progress + ")", 14, DeathCostOverlay.colour(0)));
				learner.setToolTipText("Learner discount - " + progress + " " + discount.getUnit());
				card.add(learner);
			}
		}
	}

	private static JPanel costRow(CostLine line)
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setOpaque(false);
		row.setToolTipText(line.getLabel() + " - " + exact(line.getCoins()));
		row.add(label(line.getCompactLabel(), 13, MUTED));
		row.add(label((line.isEstimate() ? "~" : "") + DeathCostEngine.shortCoins(line.getCoins()), 13, Color.WHITE),
			BorderLayout.EAST);
		return row;
	}

	private static JPanel killer(String name, DeathEstimate e)
	{
		JPanel column = column(1);
		column.add(center(label(name, 13, MUTED)));
		column.add(amount(e, 20, false));
		return column;
	}

	private static JLabel amount(DeathEstimate e, int size, boolean unit)
	{
		JLabel amount = center(title(coins(e) + (unit ? " gp" : ""), size));
		fit(amount, unit ? 185 : 90);
		amount.setForeground(DeathCostOverlay.colour(e.getTotalCost()));
		amount.setToolTipText(exact(e));
		return amount;
	}

	// Leave room for the estimate marker even on three-digit millions/billions.
	private static void fit(JLabel label, int width)
	{
		while (label.getPreferredSize().width > width && label.getFont().getSize() > 12)
		{
			label.setFont(label.getFont().deriveFont(label.getFont().getSize2D() - 1));
		}
	}

	private static JPanel prayer(EstimateSet set)
	{
		JPanel section = column(5);
		section.add(center(label(set.getMain().isPvp() ? "Protect Item (PvP)" : "Protect Item", 14, Color.WHITE)));
		boolean on = set.getScenario().isProtectItem();
		JPanel pair = pair();
		pair.add(option("Off", !on, on ? set.getOtherProtectItem() : set.getMain()));
		pair.add(option("On", on, on ? set.getMain() : set.getOtherProtectItem()));
		section.add(pair);
		return section;
	}

	private static JLabel option(String name, boolean active, DeathEstimate e)
	{
		JLabel option = center(label(name + "  " + coins(e), 14, active ? Color.WHITE : MUTED));
		fit(option, 96);
		option.setOpaque(true);
		option.setBorder(BorderFactory.createCompoundBorder(
			new MatteBorder(0, 0, 2, 0, active ? ColorScheme.BRAND_ORANGE : CARD), new EmptyBorder(6, 0, 4, 0)));
		option.setBackground(active ? ColorScheme.MEDIUM_GRAY_COLOR : CARD);
		option.setToolTipText("Protect Item " + name + (active ? " (current)" : "") + " - " + exact(e));
		return option;
	}

	private void items(DeathEstimate e)
	{
		Map<Fate, List<ItemOutcome>> groups = new EnumMap<>(Fate.class);
		for (ItemOutcome o : e.getItems())
		{
			groups.computeIfAbsent(o.getFate(), k -> new ArrayList<>()).add(o);
		}
		groups.forEach((fate, group) ->
		{
			JPanel section = column(group.size() == 1 ? 1 : 4);
			JPanel header = new JPanel(new BorderLayout(4, 0));
			header.setOpaque(false);
			boolean repair = fate == Fate.BROKEN || fate == Fate.MANGLED || fate == Fate.REBUY;
			long value = group.stream().mapToLong(repair ? ItemOutcome::getCost : ItemOutcome::getValue).sum();
			JLabel name = title(fate == Fate.DEATHBANK ? "Retrieve" : fate.getLabel(), 14);
			name.setForeground(fateColour(fate));
			header.add(name);
			if (fate == Fate.DESTROYED)
			{
				header.add(label("Unpriced", 13, LOSS), BorderLayout.EAST);
			}
			else if (value > 0)
			{
				JLabel total = label((repair ? "-" : "") + DeathCostEngine.shortCoins(value), 13, MUTED);
				total.setToolTipText((repair ? "Cost" : "Item value") + " - " + exact(value));
				header.add(total, BorderLayout.EAST);
			}
			section.add(header);
			if (group.size() == 1)
			{
				ItemOutcome item = group.get(0);
				JPanel single = new JPanel(new BorderLayout(8, 0));
				single.setOpaque(false);
				JLabel icon = tile(item);
				single.add(icon, BorderLayout.WEST);
				JLabel description = label(item.getName(), 13, MUTED);
				description.setToolTipText(icon.getToolTipText());
				section.add(description);
				single.add(section);
				body.add(single);
				return;
			}
			JPanel grid = new JPanel(new GridLayout(0, 5, 3, 3));
			grid.setOpaque(false);
			for (ItemOutcome item : group)
			{
				grid.add(tile(item));
			}
			section.add(grid);
			body.add(section);
		});
	}

	private JLabel tile(ItemOutcome item)
	{
		JLabel tile = center(label("", 13, MUTED));
		tile.setOpaque(true);
		tile.setBackground(CARD);
		tile.setPreferredSize(new Dimension(36, 36));
		tile.setToolTipText(item.getName() + " x" + item.getQuantity() + " - " + exact(item.getValue())
			+ (item.getCost() > 0 ? " (cost " + exact(item.getCost()) + ")" : ""));
		AsyncBufferedImage icon = itemManager.getImage(item.getId(), item.getQuantity(), item.getQuantity() > 1);
		if (icon != null)
		{
			icon.addTo(tile);
		}
		else
		{
			tile.setText(item.getName().isEmpty() ? "?" : item.getName().substring(0, 1));
		}
		return tile;
	}

	private static Color fateColour(Fate fate)
	{
		switch (fate)
		{
			case KEPT:
			case ALWAYS_KEPT:
				return DeathCostOverlay.colour(0);
			case GRAVE:
			case GROUND:
			case DEATHBANK:
				return DeathCostOverlay.colour(1);
			default:
				return LOSS;
		}
	}

	private static String coins(DeathEstimate e)
	{
		return (e.isEstimate() ? "~" : "") + DeathCostEngine.shortCoins(e.getTotalCost());
	}

	private static String exact(DeathEstimate e)
	{
		return (e.isEstimate() ? "Estimated " : "") + exact(e.getTotalCost());
	}

	private static String exact(long coins)
	{
		return String.format(Locale.US, "%,d gp", coins);
	}

	private static JPanel column(int gap)
	{
		JPanel panel = new JPanel(new DynamicGridLayout(0, 1, 0, gap));
		panel.setOpaque(false);
		return panel;
	}

	private static JPanel pair()
	{
		JPanel panel = new JPanel(new GridLayout(1, 2, 4, 0));
		panel.setOpaque(false);
		return panel;
	}

	static JLabel label(String text, int size, Color color)
	{
		JLabel label = new JLabel(text);
		label.setForeground(color);
		label.setFont(label.getFont().deriveFont(Font.PLAIN, (float) size));
		return label;
	}

	static JLabel title(String text, int size)
	{
		JLabel label = label(text, size, Color.WHITE);
		label.setFont(label.getFont().deriveFont(Font.BOLD));
		return label;
	}

	// Break long place names at a word boundary, without CSS pixel widths.
	static JLabel placeTitle(String text, int size)
	{
		JLabel heading = title(text, size);
		if (heading.getPreferredSize().width > PANEL_WIDTH - 40)
		{
			int middle = text.length() / 2;
			int split = text.lastIndexOf(' ', middle);
			int next = text.indexOf(' ', middle);
			if (next > 0 && (split < 0 || next - middle < middle - split))
			{
				split = next;
			}
			if (split > 0)
			{
				heading.setText("<html>" + text.substring(0, split) + "<br>" + text.substring(split + 1) + "</html>");
			}
		}
		return heading;
	}

	private static JLabel center(JLabel label)
	{
		label.setHorizontalAlignment(JLabel.CENTER);
		return label;
	}

	static JButton button(String text)
	{
		JButton button = new JButton(text);
		button.setContentAreaFilled(false);
		button.setOpaque(true);
		button.setBackground(CARD);
		button.setForeground(Color.WHITE);
		button.setFont(button.getFont().deriveFont(Font.PLAIN, 14f));
		button.setBorder(new EmptyBorder(6, 9, 6, 9));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.getModel().addChangeListener(e -> button.setBackground(button.getModel().isRollover()
			? ColorScheme.DARK_GRAY_HOVER_COLOR : CARD));
		return button;
	}

	private static JTextArea wrap(String text, Color color)
	{
		JTextArea area = wrap(text, color, BODY_WIDTH);
		area.setFont(area.getFont().deriveFont(13f));
		return area;
	}

	private static JTextArea wrap(String text, Color color, int width)
	{
		JTextArea area = new JTextArea(text);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setForeground(color);
		area.setBorder(new EmptyBorder(0, 0, 0, 0));
		// Keep RuneLite's native 16 px font readable, including in narrow, wrapped rows.
		area.setFont(area.getFont().deriveFont(Font.PLAIN, Math.max(14f, area.getFont().getSize2D())));
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setSize(width, Short.MAX_VALUE);
		return area;
	}
}
