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
import com.deathcost.engine.Location;
import com.deathcost.engine.Places;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.SwingUtilities;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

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

	private static String render(DeathScenario scenario, Places.Target target) throws Exception
	{
		EstimateSet set = EstimateSet.compute(ITEMS, scenario, null);
		EstimateSet here = target == null ? null : EstimateSet.compute(ITEMS, DeathScenario.builder().build(), null);
		List<Places.Target> picked = new ArrayList<>();
		String[] text = new String[1];
		SwingUtilities.invokeAndWait(() ->
		{
			DeathCostPanel p = new DeathCostPanel(picked::add);
			p.update(set, target, here, false);
			text[0] = p.bodyText();
		});
		return text[0];
	}

	@Test
	public void simulatedBossShowsSummaryItemsAndSpecialCases() throws Exception
	{
		Places.Target vorkath = Places.search("vorkath", 1).get(0);
		String html = render(DeathScenario.builder().location(Location.VORKATH).build(), vorkath);
		assertTrue(html.contains("Vorkath (retrieval 100k)"));
		assertTrue(html.contains("Real cost"));
		assertTrue(html.contains("Where you stand: Grave"));
		assertTrue(html.contains("Special cases"));
		assertTrue(html.contains("Attack cape(t)"));
		assertTrue(html.contains("before your next unsafe death"));
	}

	@Test
	public void simulatedWildernessNamesTheChoiceNotTheStandInLevel() throws Exception
	{
		Places.Target deep = Places.search("above level 20", 1).get(0);
		String html = render(DeathScenario.builder().wildernessLevel(deep.getWildernessLevel()).build(), deep);
		assertTrue(html.contains("Wilderness, above level 20 (PvP)"));
		assertFalse(html.contains("Wilderness level 21"));
		assertTrue(html.contains("If a player kills you"));
		assertTrue(html.contains("Broken (still yours)"));
	}

	@Test
	public void resultsDescribeTheRule()
	{
		assertTrue(DeathCostPanel.describe(Places.search("vorkath", 1).get(0)).equals("retrieval 100k"));
		assertTrue(DeathCostPanel.describe(Places.search("inferno", 1).get(0)).equals("safe"));
		assertTrue(DeathCostPanel.describe(Places.search("yama", 1).get(0)).equals("grave, learner discount"));
		assertTrue(DeathCostPanel.describe(Places.search("cerberus", 1).get(0)).equals("grave"));
	}
}
