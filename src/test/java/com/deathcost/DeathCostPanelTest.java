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
import com.deathcost.engine.Fate;
import com.deathcost.engine.ItemOutcome;
import com.deathcost.engine.Location;
import com.deathcost.engine.Places;
import com.deathcost.engine.RecoveryPlan;
import com.deathcost.engine.RecoveryPlan.Status;
import com.deathcost.engine.RecoveryPlan.Step;
import com.deathcost.engine.RecoveryPlan.StepKind;
import com.deathcost.engine.RecoveryPlans;
import com.deathcost.engine.RecoverySpots;
import com.deathcost.engine.Respawn;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

public class DeathCostPanelTest
{
	private static final List<DeathItem> ITEMS = Arrays.asList(
		new DeathItem(20997, "Twisted bow", 1, 1_400_000_000L, true),
		new DeathItem(26382, "Torva full helm", 1, 250_000_000L, true),
		new DeathItem(25865, "Bow of faerdhinen", 1, 30_000_000L, true),
		new DeathItem(19547, "Necklace of anguish", 1, 15_000_000L, true),
		new DeathItem(9747, "Attack cape(t)", 1, 59_400L, false),
		new DeathItem(6570, "Fire cape", 1, 0, false),
		new DeathItem(11941, "Looting bag", 1, 0, false));

	private static DeathCostPanel render(String query, Integer count, List<Places.Target> picked)
	{
		return render(query, count, picked, null, null);
	}

	private static DeathCostPanel render(String query, Integer count, List<Places.Target> picked, RecoveryPlan plan,
		String guidingTo)
	{
		Places.Target target = query == null ? null : Places.search(query, 1).get(0);
		DeathScenario scenario = DeathScenario.builder().location(target == null ? Location.DEFAULT : target.getLocation())
			.wildernessLevel(target == null ? 0 : target.getWildernessLevel()).killCount(count).build();
		EstimateSet set = EstimateSet.compute(ITEMS, scenario, null);
		EstimateSet here = target == null ? null : EstimateSet.compute(ITEMS, DeathScenario.builder().build(), null);
		DeathCostPanel panel = new DeathCostPanel(mock(ItemManager.class), picked::add);
		panel.update(set, target, here, false, plan, guidingTo);
		return panel;
	}

	private static void layout(Container root)
	{
		root.doLayout();
		for (Component child : root.getComponents())
		{
			if (child instanceof Container)
			{
				layout((Container) child);
			}
		}
	}

	private static <T extends Component> Stream<T> find(Container root, Class<T> type)
	{
		return Stream.concat(type.isInstance(root) ? Stream.of(type.cast(root)) : Stream.empty(),
			Arrays.stream(root.getComponents()).filter(Container.class::isInstance)
				.flatMap(c -> find((Container) c, type)));
	}

	private static boolean has(DeathCostPanel panel, String text)
	{
		return find(panel, JLabel.class).anyMatch(l -> l.isVisible() && text.equals(l.getText()));
	}

	private static List<String> lines(DeathCostPanel panel)
	{
		return find(panel, JTextArea.class).map(JTextArea::getText).collect(Collectors.toList());
	}

	private static void key(JTextField field, String key)
	{
		KeyStroke stroke = KeyStroke.getKeyStroke(key);
		Object binding = field.getInputMap().get(stroke);
		KeyEvent event = new KeyEvent(field, KeyEvent.KEY_PRESSED, 0, 0, stroke.getKeyCode(), KeyEvent.CHAR_UNDEFINED);
		assertTrue(SwingUtilities.notifyAction(field.getActionMap().get(binding), stroke, event, field, 0));
	}

	@Test
	public void simulatedBossShowsCostItemsAndCollapsedDetails() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Places.Target> picked = new ArrayList<>();
			DeathCostPanel panel = render("vorkath", null, picked);
			assertTrue(has(panel, "Vorkath"));
			assertTrue(has(panel, "100k gp"));
			assertTrue(has(panel, "Item retrieval"));
			assertTrue(has(panel, "Protect Item"));
			assertTrue(has(panel, "Retrieve"));
			assertTrue(find(panel, JLabel.class).anyMatch(l -> "Attack cape(t) x1 - 59,400 gp".equals(l.getToolTipText())));
			assertFalse(find(panel, JTextArea.class).findAny().isPresent());
			find(panel, JButton.class).filter(b -> b.getText().contains("Rules")).findFirst().get().doClick(0);
			assertTrue(find(panel, JTextArea.class).anyMatch(a -> a.getText().contains("before your next unsafe death")));
			find(panel, JButton.class).filter(b -> b.getText().contains("Back to here")).findFirst().get().doClick(0);
			assertEquals(1, picked.size());
			assertNull(picked.get(0));
		});
	}

	@Test
	public void recoveryShowsBankAndTravelInOrderAndKeepsWarningsVisible() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Step> steps = List.of(new Step(StepKind.BANK, "Bank first"),
				new Step(StepKind.TRAVEL, "Ring of dueling: Castle Wars"),
				new Step(StepKind.OBSTACLE, "Climb down ladder"),
				new Step(StepKind.TRAVEL, "Fairy ring: CIR"),
				new Step(StepKind.TRAVEL, "Fremennik sea boots: Rellekka"));
			ItemOutcome ring = new ItemOutcome(2552, "Ring of dueling(8)", 1, Fate.DEATHBANK, 1000, 0, true);
			RecoveryPlan plan = RecoveryPlan.builder().status(Status.ROUTE)
				.spot(RecoverySpots.forLocation(Location.VORKATH)).respawn(Respawn.EDGEVILLE).ticks(315)
				.steps(RecoveryPlans.markLostItems(steps, List.of(ring), null)).build();
			DeathCostPanel panel = render("vorkath", null, new ArrayList<>(), plan, null);
			assertTrue(has(panel, "Recovery plan"));
			assertTrue(has(panel, "Retrieve from"));
			assertTrue(has(panel, "Exact"));
			assertTrue(has(panel, "~3 min"));
			assertEquals(List.of("Torfinn, Rellekka docks or Ungael", "Edgeville", "Bank first",
				"Ring of dueling: Castle Wars", "You respawn without it.\nOpen your bank once to check for a spare.",
				"Fairy ring: CIR", "Fremennik sea boots: Rellekka"), lines(panel));
			panel.setSize(225, panel.getPreferredSize().height);
			layout(panel);
			find(panel, JTextArea.class).forEach(area ->
				assertTrue(area.getText(), area.getHeight() >= area.getPreferredSize().height));
		});
	}

	@Test
	public void lostTeleportAdviceReflectsTheLastBankCheck() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			for (boolean spare : new boolean[]{true, false})
			{
				Step cape = new Step(StepKind.TRAVEL, "Construction cape: Tele to POH", "Construction cape", spare);
				RecoveryPlan plan = RecoveryPlan.builder().status(Status.ROUTE)
					.steps(List.of(cape, new Step(StepKind.TRAVEL, "K: Waterbirth Island Portal"))).build();
				DeathCostPanel panel = render("vorkath", null, new ArrayList<>(), plan, null);
				assertEquals(List.of("Construction cape: Tele to POH",
					spare ? "You respawn without it.\nGrab your banked spare."
						: "You won't keep it. No spare.\nBank it before the fight.",
					"K: Waterbirth Island Portal"), lines(panel));
			}
		});
	}

	@Test
	public void nearbyRouteKeepsTravelTimeAndShowsRemainingDistance() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			RecoveryPlan plan = RecoveryPlan.builder().status(Status.ROUTE).ticks(200).tilesShort(6)
				.steps(List.of(new Step(StepKind.TRAVEL, "The Tomat"))).build();
			DeathCostPanel panel = render("blue moon", null, new ArrayList<>(), plan, null);
			assertTrue(has(panel, "~2 min"));
			assertEquals(List.of("The Tomat", "Gets you within 6 tiles."), lines(panel));
			RecoveryPlan walking = plan.toBuilder().steps(List.of()).tilesShort(1).build();
			assertEquals(List.of("On foot", "Gets you within 1 tile."),
				lines(render(null, null, new ArrayList<>(), walking, null)));
		});
	}

	@Test
	public void walkingRouteShowsApproximateGraveAndAssumedRespawn() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			RecoveryPlan plan = RecoveryPlan.builder().status(Status.ROUTE)
				.spot(RecoverySpots.forTarget(Places.search("araxxor", 1).get(0)))
				.respawn(Respawn.LUMBRIDGE).respawnAssumed(true)
				.steps(List.of(new Step(StepKind.OBSTACLE, "Open door"))).build();
			DeathCostPanel panel = render("araxxor", null, new ArrayList<>(), plan, null);
			assertTrue(has(panel, "Grave"));
			assertTrue(has(panel, "Approx."));
			assertTrue(has(panel, "Respawn"));
			assertTrue(has(panel, "Assumed"));
			assertEquals(List.of("Outside Araxxor's lair, Morytania Spider Cave", "Lumbridge", "On foot"), lines(panel));
		});
	}

	@Test
	public void recoveryWithoutDirectionsShowsOneStatus() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			RecoveryPlan safe = RecoveryPlan.builder().status(Status.NOTHING_TO_RECOVER).build();
			assertEquals(List.of("Nothing to recover."), lines(render("inferno", null, new ArrayList<>(), safe, null)));
			RecoveryPlan beside = RecoveryPlan.builder().status(Status.BESIDE_GRAVE)
				.spot(RecoverySpots.forLocation(Location.YAMA)).build();
			DeathCostPanel yama = render("yama", 4, new ArrayList<>(), beside, null);
			assertTrue(has(yama, "Respawn"));
			assertEquals(List.of("The Voice of Yama, next to your grave"), lines(yama));
			RecoveryPlan unknown = RecoveryPlan.builder().status(Status.NO_SPOT).respawn(Respawn.FALADOR).build();
			assertEquals(List.of("Falador", "Exact location unknown."),
				lines(render(null, null, new ArrayList<>(), unknown, null)));
			RecoveryPlan asking = unknown.toBuilder().status(Status.ASKING)
				.spot(RecoverySpots.forLocation(Location.VORKATH)).build();
			assertTrue(lines(render("vorkath", null, new ArrayList<>(), asking, null)).contains("Finding a route..."));
			RecoveryPlan missing = asking.toBuilder().status(Status.NO_SHORTEST_PATH).build();
			assertTrue(lines(render("vorkath", null, new ArrayList<>(), missing, null))
				.contains("Install or turn on the Shortest Path plugin."));
			RecoveryPlan failed = asking.toBuilder().status(Status.NO_ROUTE).build();
			DeathCostPanel panel = render("vorkath", null, new ArrayList<>(), failed, null);
			assertEquals(List.of("Torfinn, Rellekka docks or Ungael", "Falador", "No complete route found."), lines(panel));
			assertFalse(has(panel, "Partial route"));
		});
	}

	@Test
	public void partialRouteShowsStepsAndReasonWithoutAnArrivalTime() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			String reason = RecoveryPlanner.noRouteReason("SEARCH_EXHAUSTED");
			RecoveryPlan plan = RecoveryPlan.builder().status(Status.NO_ROUTE).reason(reason).ticks(500)
				.tilesShort(Integer.MAX_VALUE).steps(List.of(new Step(StepKind.TRAVEL, "Mastering Mixology Minigame Teleport"),
					new Step(StepKind.TRAVEL, "The Tomat"))).build();
			DeathCostPanel panel = render("blue moon", null, new ArrayList<>(), plan, null);
			assertTrue(has(panel, "Partial route"));
			assertEquals(List.of("Mastering Mixology Minigame Teleport", "The Tomat", reason), lines(panel));
			assertFalse(has(panel, "~5 min"));
			assertEquals(List.of(reason), lines(render(null, null, new ArrayList<>(),
				plan.toBuilder().steps(List.of()).build(), null)));
		});
	}

	@Test
	public void guideCanStopIndependentlyOfThePlan() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			DeathCostPanel panel = render(null, null, new ArrayList<>(), null, "your grave");
			Runnable stop = mock(Runnable.class);
			panel.setOnStopGuide(stop);
			assertTrue(lines(panel).contains("Shortest Path is leading you to your grave."));
			find(panel, JButton.class).filter(b -> b.getText().equals("Stop")).findFirst().get().doClick(0);
			verify(stop).run();
			panel.update(EstimateSet.compute(ITEMS, DeathScenario.builder().build(), null), null, null, false);
			assertFalse(find(panel, JButton.class).anyMatch(b -> b.getText().equals("Stop")));
		});
	}

	@Test
	public void simulatedWildernessNamesTheChoiceNotTheStandInLevel() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			DeathCostPanel panel = render("above level 20", null, new ArrayList<>());
			assertTrue(has(panel, "Wilderness above 20"));
			assertFalse(has(panel, "Wilderness level 21"));
			assertTrue(has(panel, "Player"));
			assertTrue(has(panel, "Monster"));
			assertTrue(has(panel, "Kept broken"));
			assertTrue(has(panel, "Repairs"));
			assertTrue(has(panel, "15.2m"));
			assertTrue(has(panel, "100k"));
			assertTrue(has(panel, "On  150k"));
		});
	}

	@Test
	public void safeAndDiscountedDeaths() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			DeathCostPanel safe = render("inferno", null, new ArrayList<>());
			assertTrue(has(safe, "Safe death"));
			assertTrue(has(safe, "0 gp"));
			assertFalse(has(safe, "Protect Item"));
			DeathCostPanel yama = render("yama", 4, new ArrayList<>());
			assertTrue(has(yama, "25k gp"));
			assertTrue(has(yama, "75% off  (4/10)"));
			assertTrue(has(yama, "Death's Office"));
			assertTrue(has(render("yama", null, new ArrayList<>()), "Count unknown - full fee"));
		});
	}

	@Test
	public void estimatedStackHasQuantityAndExactValue() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			ItemManager manager = mock(ItemManager.class);
			DeathCostPanel panel = new DeathCostPanel(manager, target -> {});
			List<DeathItem> items = new ArrayList<>(ITEMS);
			items.add(new DeathItem(995, "Coins", 200_000, 1, true));
			panel.update(EstimateSet.compute(items, DeathScenario.builder().build(), null), null, null, false);
			verify(manager).getImage(995, 200_000, true);
			assertTrue(has(panel, "~101k gp"));
			assertTrue(has(panel, "~ Estimated cost"));
			assertTrue(find(panel, JLabel.class).anyMatch(l -> "Coins x200000 - 200,000 gp".equals(l.getToolTipText())));
		});
	}

	@Test
	public void placeNamesFitTheNarrowCard() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			for (Places.Target target : Places.all())
			{
				JLabel title = DeathCostPanel.placeTitle(PlaceSearch.name(target), 16);
				assertTrue(target.getLabel(), title.getPreferredSize().width <= 189);
			}
		});
	}

	@Test
	public void suggestionsAppearInsideScrollWrapperAndEnterPicksFirst() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Places.Target> picked = new ArrayList<>();
			DeathCostPanel panel = render(null, null, picked);
			JTextField field = find(panel, JTextField.class).findFirst().get();
			JList<?> list = find(panel, JList.class).findFirst().get();
			JComponent wrapper = panel.getWrappedPanel();
			wrapper.setSize(242, 420);
			layout(wrapper);
			int originalHeight = panel.getHeight();
			assertFalse(list.isVisible());
			field.setText("vor");
			field.replaceSelection("k");
			layout(wrapper);
			assertTrue(panel.getHeight() > originalHeight);
			assertTrue(list.isVisible());
			assertTrue(list.getCellBounds(0, 0).height > field.getHeight());
			assertTrue(list.getVisibleRect().contains(list.getCellBounds(0, 0)));
			assertTrue(list.getWidth() >= 200);
			assertEquals(Places.search("vork", 1).get(0), list.getSelectedValue());
			key(field, "ENTER");
			assertEquals(Location.VORKATH, picked.get(0).getLocation());
			assertEquals("", field.getText());
			assertFalse(list.isVisible());
		});
	}

	@Test
	public void arrowsEscapeAndMouseUseTheFuzzyRanking() throws Exception
	{
		SwingUtilities.invokeAndWait(() ->
		{
			List<Places.Target> picked = new ArrayList<>();
			DeathCostPanel panel = render(null, null, picked);
			JTextField field = find(panel, JTextField.class).findFirst().get();
			JList<?> list = find(panel, JList.class).findFirst().get();
			field.setText("wildy");
			key(field, "DOWN");
			assertEquals(1, list.getSelectedIndex());
			key(field, "UP");
			assertEquals(0, list.getSelectedIndex());
			key(field, "DOWN");
			key(field, "ENTER");
			assertEquals(Places.search("wildy", 2).get(1), picked.get(0));
			field.setText("zzzzzz");
			assertFalse(list.isVisible());
			assertTrue(has(panel, "No match. Try \"Slayer task\"."));
			field.setText("gg");
			key(field, "ESCAPE");
			assertEquals("", field.getText());
			assertFalse(list.isVisible());
			field.setText("gg");
			panel.getWrappedPanel().setSize(242, 420);
			layout(panel.getWrappedPanel());
			list.dispatchEvent(new MouseEvent(list, MouseEvent.MOUSE_CLICKED, 0, 0, list.getWidth() - 2, 4,
				1, false, MouseEvent.BUTTON1));
			assertEquals(Location.GROTESQUE_GUARDIANS, picked.get(1).getLocation());
		});
	}

	@Test
	public void resultsDescribeTheRule()
	{
		assertEquals("retrieval 100k", PlaceSearch.describe(Places.search("vorkath", 1).get(0)));
		assertEquals("safe", PlaceSearch.describe(Places.search("inferno", 1).get(0)));
		assertEquals("grave, learner discount", PlaceSearch.describe(Places.search("yama", 1).get(0)));
		assertEquals("grave", PlaceSearch.describe(Places.search("cerberus", 1).get(0)));
	}
}
