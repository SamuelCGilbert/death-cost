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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.util.Text;

/**
 * Kill counts for learner discounts, read from "Your X kill count is: N." and saved per account.
 */
@Singleton
class KillCounts
{
	private static final Pattern KC = Pattern.compile(
		"Your (.+?) (?:kill|completion|success|clear) count is: ([\\d,]+)", Pattern.CASE_INSENSITIVE);

	@Inject
	private ConfigManager configManager;

	/** Returns true when the message held a kill count. */
	boolean onGameMessage(String message)
	{
		Matcher m = KC.matcher(Text.removeTags(message));
		if (!m.find())
		{
			return false;
		}
		try
		{
			int count = Integer.parseInt(m.group(2).replace(",", ""));
			configManager.setRSProfileConfiguration(DeathCostConfig.GROUP, key(m.group(1)), count);
			return true;
		}
		catch (NumberFormatException e)
		{
			return false;
		}
	}

	Integer get(String name)
	{
		String v = configManager.getRSProfileConfiguration(DeathCostConfig.GROUP, key(name));
		if (v == null)
		{
			return null;
		}
		try
		{
			return Integer.parseInt(v);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}

	static String key(String name)
	{
		return "kc." + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
	}
}
