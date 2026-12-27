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

	@ConfigItem(keyName = "showOverlay", name = "Show overlay", description = "Show the death cost box on screen",
		section = overlaySection, position = 0)
	default boolean showOverlay()
	{
		return true;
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
		description = "Add a side panel with every item's fate and the notes", section = overlaySection, position = 5)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(keyName = "assumeLearnerDiscount", name = "Assume learner discount",
		description = "When a kill count isn't known yet, assume you still get the 75% learner discount "
			+ "(DT2 bosses, Yama, Colosseum, Doom, Fractured Archive) and Zulrah's free retrieval",
		section = activitySection, position = 0)
	default boolean assumeLearnerDiscount()
	{
		return false;
	}

	@ConfigItem(keyName = "tobEntryMode", name = "ToB: Entry Mode",
		description = "You're doing Theatre of Blood Entry Mode (free retrieval)", section = activitySection, position = 1)
	default boolean tobEntryMode()
	{
		return false;
	}

	@ConfigItem(keyName = "toaDeathInvocations", name = "ToA: death invocations",
		description = "Your Tombs of Amascut raid uses a limited-attempts invocation, so a team wipe costs up to 500k",
		section = activitySection, position = 2)
	default boolean toaDeathInvocations()
	{
		return false;
	}
}
