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

import com.deathcost.engine.DeathCostEngine;
import com.deathcost.engine.ItemRules;
import com.deathcost.engine.Location;
import com.deathcost.engine.LocationKind;
import com.deathcost.engine.Places;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.client.ui.ColorScheme;

/** Inline suggestions keep keyboard focus in the query field. */
final class PlaceSearch extends JPanel
{
	private static final int MAX_RESULTS = 8;
	private final JTextField field = new JTextField();
	private final JLabel hint = DeathCostPanel.label("Search boss or place", 14, DeathCostPanel.MUTED);
	private final JButton clear = DeathCostPanel.button("\u00d7");
	private final JList<Places.Target> matches = new JList<>();
	private final JLabel empty = DeathCostPanel.label("No match. Try \"Slayer task\".", 13, DeathCostPanel.MUTED);
	private final Consumer<Places.Target> onSimulate;
	private final DeathCostPanel root;

	PlaceSearch(DeathCostPanel root, Consumer<Places.Target> onSimulate)
	{
		super(new BorderLayout());
		this.root = root;
		this.onSimulate = onSimulate;
		setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JPanel bar = new JPanel(new BorderLayout());
		bar.setOpaque(false);
		field.setOpaque(false);
		field.setBorder(new EmptyBorder(8, 9, 8, 4));
		field.setFont(field.getFont().deriveFont(Font.PLAIN, 14f));
		field.setForeground(Color.WHITE);
		field.setCaretColor(Color.WHITE);
		field.getAccessibleContext().setAccessibleName(hint.getText());
		field.setLayout(new BorderLayout());
		field.add(hint);
		bar.add(field);
		clear.setFocusable(false);
		clear.setToolTipText("Clear search (Esc)");
		clear.addActionListener(e -> field.setText(""));
		clear.setVisible(false);
		bar.add(clear, BorderLayout.EAST);
		add(bar, BorderLayout.NORTH);

		matches.setFocusable(false);
		matches.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		matches.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		matches.setCellRenderer((list, target, index, selected, focus) -> row(target, selected));
		MouseAdapter mouse = new MouseAdapter()
		{
			@Override
			public void mouseMoved(MouseEvent e)
			{
				matches.setSelectedIndex(matches.locationToIndex(e.getPoint()));
			}

			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (SwingUtilities.isLeftMouseButton(e))
				{
					matches.setSelectedIndex(matches.locationToIndex(e.getPoint()));
					pick();
				}
			}
		};
		matches.addMouseListener(mouse);
		matches.addMouseMotionListener(mouse);
		matches.setVisible(false);
		add(matches, BorderLayout.CENTER);
		empty.setBorder(new EmptyBorder(5, 8, 7, 8));
		empty.setVisible(false);
		add(empty, BorderLayout.SOUTH);

		field.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				refresh();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				refresh();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				refresh();
			}
		});
		field.registerKeyboardAction(e -> pick(), KeyStroke.getKeyStroke("ENTER"), WHEN_FOCUSED);
		field.registerKeyboardAction(e -> move(-1), KeyStroke.getKeyStroke("UP"), WHEN_FOCUSED);
		field.registerKeyboardAction(e -> move(1), KeyStroke.getKeyStroke("DOWN"), WHEN_FOCUSED);
		field.registerKeyboardAction(e -> field.setText(""), KeyStroke.getKeyStroke("ESCAPE"), WHEN_FOCUSED);
	}

	private void refresh()
	{
		String query = field.getText();
		hint.setVisible(query.isEmpty());
		clear.setVisible(!query.isEmpty());
		Places.Target[] targets = Places.search(query, MAX_RESULTS).toArray(new Places.Target[0]);
		matches.setListData(targets);
		matches.setVisible(targets.length > 0);
		if (targets.length > 0)
		{
			matches.setSelectedIndex(0);
		}
		empty.setVisible(targets.length == 0 && !query.isBlank());
		// PluginPanel lives in the north of a scrollable wrapper. Its height changes with the list.
		root.revalidate();
		root.repaint();
	}

	private void move(int delta)
	{
		int index = matches.getSelectedIndex() + delta;
		if (index >= 0 && index < matches.getModel().getSize())
		{
			matches.setSelectedIndex(index);
			matches.ensureIndexIsVisible(index);
		}
	}

	private void pick()
	{
		Places.Target target = matches.getSelectedValue();
		if (target != null)
		{
			field.setText("");
			onSimulate.accept(target);
		}
	}

	private static JPanel row(Places.Target target, boolean selected)
	{
		JPanel row = new JPanel(new BorderLayout(0, 1));
		row.setBackground(selected ? ColorScheme.MEDIUM_GRAY_COLOR : ColorScheme.DARKER_GRAY_COLOR);
		row.setBorder(BorderFactory.createCompoundBorder(
			new MatteBorder(0, 3, 0, 0, selected ? ColorScheme.BRAND_ORANGE : row.getBackground()),
			new EmptyBorder(5, 6, 5, 4)));
		row.add(DeathCostPanel.placeTitle(name(target), 14), BorderLayout.NORTH);
		row.add(DeathCostPanel.label(describe(target), 13, DeathCostPanel.MUTED), BorderLayout.SOUTH);
		return row;
	}

	static String name(Places.Target target)
	{
		if (target.getWildernessLevel() > 0 && target.getLabel().startsWith("Wilderness"))
		{
			int level = ItemRules.DEEP_WILDERNESS_LEVEL;
			return target.getWildernessLevel() > level ? "Wilderness above " + level : "Wilderness " + level + " or below";
		}
		return target.getLabel();
	}

	static String describe(Places.Target t)
	{
		Location l = t.getLocation();
		if (t.getWildernessLevel() > 0 || l.getKind() == LocationKind.ALWAYS_PVP)
		{
			if (l.getKind() == LocationKind.ALWAYS_PVP)
			{
				return "PvP, any death";
			}
			return t.getLabel().startsWith("Wilderness") ? "PvP" : "PvP, Wilderness " + t.getWildernessLevel();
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
}
