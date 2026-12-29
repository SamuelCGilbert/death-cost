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

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(DeathCostConfig.GROUP)
public interface DeathCostConfig extends Config
{
	String GROUP = "deathcost";

	@ConfigSection(name = "Overlay", description = "What the on-screen box shows", position = 0)
	String overlaySection = "overlay";

	@ConfigSection(name = "Activity settings", description = "Things the plugin can't read from the game", position = 1)
	String activitySection = "activity";

	@ConfigSection(name = "Getting back", description = "Recovery routes through the Shortest Path plugin",
		position = 2)
	String recoverySection = "recovery";

	@ConfigItem(keyName = "recoveryPlan", name = "Recovery plan",
		description = "Show in the side panel how you'd get back to your items, using the Shortest Path plugin",
		section = recoverySection, position = 0)
	default boolean recoveryPlan()
	{
		return true;
	}

	@ConfigItem(keyName = "guideToGrave", name = "Guide me after a death",
		description = "After you die, point Shortest Path at your grave or retrieval point. The route is cleared once "
			+ "the grave is gone or you get there", section = recoverySection, position = 1)
	default boolean guideToGrave()
	{
		return true;
	}

	@ConfigItem(keyName = "showOverlay", name = "Show overlay",
		description = "Show the death cost box on screen (the side panel always has it)",
		section = overlaySection, position = 0)
	default boolean showOverlay()
	{
		return false;
	}

	@ConfigItem(keyName = "hideWhenSafe", name = "Hide when free",
		description = "Hide the box when dying here costs nothing", section = overlaySection, position = 1)
	default boolean hideWhenSafe()
	{
		return false;
	}

	@ConfigItem(keyName = "showBreakdown", name = "Show breakdown",
		description = "List what the cost is made of (fees, items lost, repairs)", section = overlaySection, position = 2)
	default boolean showBreakdown()
	{
		return true;
	}

	@ConfigItem(keyName = "showProtectItem", name = "Compare Protect Item",
		description = "Also show the cost with Protect Item switched the other way", section = overlaySection, position = 3)
	default boolean showProtectItem()
	{
		return true;
	}

	@ConfigItem(keyName = "showAlternatives", name = "Show Death's Office cost",
		description = "Also show what reclaiming from Death's Office would cost", section = overlaySection, position = 4)
	default boolean showAlternatives()
	{
		return true;
	}

	@ConfigItem(keyName = "showPanel", name = "Side panel",
		description = "Add a side panel with the cost, a boss search and the special cases", section = overlaySection,
		position = 5)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(keyName = "tobEntryMode", name = "ToB: Entry Mode",
		description = "You're doing Theatre of Blood Entry Mode (free retrieval)", section = activitySection, position = 0)
	default boolean tobEntryMode()
	{
		return false;
	}

	@ConfigItem(keyName = "toaDeathInvocations", name = "ToA: death invocations",
		description = "Your Tombs of Amascut raid uses a limited-attempts invocation, so a team wipe costs up to 500k",
		section = activitySection, position = 1)
	default boolean toaDeathInvocations()
	{
		return false;
	}
}
