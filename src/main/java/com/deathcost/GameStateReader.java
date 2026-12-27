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

import com.deathcost.engine.AccountType;
import com.deathcost.engine.DeathItem;
import com.deathcost.engine.DeathScenario;
import com.deathcost.engine.ItemRules;
import com.deathcost.engine.Location;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.EnumComposition;
import net.runelite.api.EnumID;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.SkullIcon;
import net.runelite.api.WorldType;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/**
 * Reads the player's items and situation from the client. Call on the client thread.
 */
@Singleton
class GameStateReader
{
	private static final int[] RUNE_POUCH_AMOUNTS = {
		VarbitID.RUNE_POUCH_QUANTITY_1, VarbitID.RUNE_POUCH_QUANTITY_2, VarbitID.RUNE_POUCH_QUANTITY_3,
		VarbitID.RUNE_POUCH_QUANTITY_4, VarbitID.RUNE_POUCH_QUANTITY_5, VarbitID.RUNE_POUCH_QUANTITY_6
	};
	private static final int[] RUNE_POUCH_TYPES = {
		VarbitID.RUNE_POUCH_TYPE_1, VarbitID.RUNE_POUCH_TYPE_2, VarbitID.RUNE_POUCH_TYPE_3,
		VarbitID.RUNE_POUCH_TYPE_4, VarbitID.RUNE_POUCH_TYPE_5, VarbitID.RUNE_POUCH_TYPE_6
	};

	@Inject
	private Client client;

	@Inject
	private ItemManager itemManager;

	@Inject
	private DeathCostConfig config;

	/** Worn items, inventory, the rune pouch's runes and the looting bag's last known contents. */
	List<DeathItem> carriedItems()
	{
		List<DeathItem> items = new ArrayList<>();
		addContainer(items, client.getItemContainer(InventoryID.WORN));
		addContainer(items, client.getItemContainer(InventoryID.INV));
		// the looting bag is always lost and its contents count as unprotected items (Items Kept on Death);
		// the client only knows them after the bag has been checked this session
		addContainer(items, client.getItemContainer(InventoryID.LOOTING_BAG));
		if (hasRunePouch(items))
		{
			addRunePouch(items);
		}
		return items;
	}

	/** Prices and names for an item set from another plugin. */
	List<DeathItem> priced(List<int[]> idQuantities)
	{
		List<DeathItem> items = new ArrayList<>();
		for (int[] iq : idQuantities)
		{
			DeathItem i = toDeathItem(iq[0], iq[1]);
			if (i != null)
			{
				items.add(i);
			}
		}
		return items;
	}

	/** The situation right here, assuming a monster kills you. */
	DeathScenario currentScenario()
	{
		DeathScenario.DeathScenarioBuilder b = DeathScenario.builder();
		Player me = client.getLocalPlayer();
		Location location = Location.DEFAULT;
		int wildy = 0;
		if (me != null)
		{
			WorldPoint wp = WorldPoint.fromLocalInstance(client, me.getLocalLocation());
			if (wp != null)
			{
				location = Location.fromRegion(wp.getRegionID());
				if (client.getVarbitValue(VarbitID.INSIDE_WILDERNESS) == 1)
				{
					wildy = wildernessLevel(wp);
				}
			}
			int skull = me.getSkullIcon();
			// every skull icon except the Fight Pit one means skulled (loot-key and surge icons are skulls too)
			b.skulled(skull != SkullIcon.NONE && skull != SkullIcon.SKULL_FIGHT_PIT);
		}
		if (client.getVarbitValue(VarbitID.RAIDS_CLIENT_INDUNGEON) == 1)
		{
			location = Location.CHAMBERS_OF_XERIC;
		}
		EnumSet<WorldType> types = client.getWorldType();
		boolean pvpWorld = types.contains(WorldType.PVP) && client.getVarbitValue(VarbitID.PVP_AREA_CLIENT) == 1;

		b.location(location)
			.wildernessLevel(wildy)
			.pvpWorld(pvpWorld)
			.highRisk(types.contains(WorldType.HIGH_RISK))
			.protectItem(client.getVarbitValue(VarbitID.PRAYER_PROTECTITEM) == 1)
			.accountType(AccountType.fromVarbit(client.getVarbitValue(VarbitID.IRONMAN)))
			.killCount(killCount(location))
			.tobEntryMode(config.tobEntryMode())
			.toaDeathInvocations(config.toaDeathInvocations())
			.ancientStaffPrice(itemManager.getItemPrice(ItemRules.ANCIENT_STAFF));
		return b.build();
	}

	boolean isDeadman()
	{
		EnumSet<WorldType> types = client.getWorldType();
		return types.contains(WorldType.DEADMAN) || types.contains(WorldType.SEASONAL);
	}

	/**
	 * The count a place's learner discount (or Zulrah's free retrieval) depends on, read from the same varps the
	 * game's own fee script uses (clientscript gravestone_generic_fee_modifiers, cache 2026-10-20); null when the
	 * place has no such rule. Call on the client thread.
	 */
	Integer killCount(Location location)
	{
		switch (location)
		{
			case ZULRAH:
				// also summed client-side by proc ca_total_killcount_boss, so the client receives it
				return client.getVarpValue(VarPlayerID.TOTAL_SNAKEBOSS_KILLS);
			case VARDORVIS:
				return client.getVarpValue(VarPlayerID.TOTAL_VARDORVIS_KILLS);
			case DUKE_SUCELLUS:
				return client.getVarpValue(VarPlayerID.TOTAL_DUKE_SUCELLUS_KILLS);
			case THE_WHISPERER:
				return client.getVarpValue(VarPlayerID.TOTAL_WHISPERER_KILLS);
			case THE_LEVIATHAN:
				return client.getVarpValue(VarPlayerID.TOTAL_LEVIATHAN_KILLS);
			case YAMA:
				return client.getVarpValue(VarPlayerID.TOTAL_YAMA_KILLS);
			case FORTIS_COLOSSEUM:
				return client.getVarpValue(VarPlayerID.TOTAL_COLOSSEUM_WAVES_COMPLETED);
			case DOOM_OF_MOKHAIOTL:
				return client.getVarpValue(VarPlayerID.TOTAL_DOM_LEVELS);
			case FRACTURED_ARCHIVE:
				return client.getVarpValue(VarPlayerID.TOTAL_COMPLETED_THEFRACTUREDARCHIVE);
			case MAGGOT_KING:
				return client.getVarbitValue(VarbitID.MAGGOT_KING_REDUCED_DEATH_FEE_KILLS);
			default:
				return null;
		}
	}

	/** The scenario for dying at a searched place instead of here, with this account's state. */
	DeathScenario scenarioAt(com.deathcost.engine.Places.Target target)
	{
		Location loc = target.getLocation();
		return currentScenario().toBuilder()
			.location(loc)
			.wildernessLevel(target.getWildernessLevel())
			.pvpWorld(false)
			.killCount(killCount(loc))
			.build();
	}

	/**
	 * Wilderness level from the position: 8 tiles per level from y=3520 above ground and y=9920 below (the formula
	 * RuneLite's PvpUtil used). The game's own number can differ by one at some borders.
	 */
	static int wildernessLevel(WorldPoint wp)
	{
		int y = wp.getY();
		int level = y > 6400 ? (y - 9920) / 8 + 1 : (y - 3520) / 8 + 1;
		return Math.max(1, level);
	}

	private void addContainer(List<DeathItem> out, ItemContainer container)
	{
		if (container == null)
		{
			return;
		}
		for (Item item : container.getItems())
		{
			if (item.getId() <= 0 || item.getQuantity() <= 0)
			{
				continue;
			}
			DeathItem d = toDeathItem(item.getId(), item.getQuantity());
			if (d != null)
			{
				out.add(d);
			}
		}
	}

	private boolean hasRunePouch(List<DeathItem> items)
	{
		for (DeathItem i : items)
		{
			int id = i.getId();
			if (id == ItemID.BH_RUNE_POUCH || id == ItemID.BH_RUNE_POUCH_TROUVER
				|| id == ItemID.DIVINE_RUNE_POUCH || id == ItemID.DIVINE_RUNE_POUCH_TROUVER)
			{
				return true;
			}
		}
		return false;
	}

	private void addRunePouch(List<DeathItem> out)
	{
		EnumComposition runes = client.getEnum(EnumID.RUNEPOUCH_RUNE);
		for (int i = 0; i < RUNE_POUCH_AMOUNTS.length; i++)
		{
			int amount = client.getVarbitValue(RUNE_POUCH_AMOUNTS[i]);
			int type = client.getVarbitValue(RUNE_POUCH_TYPES[i]);
			if (amount <= 0 || type <= 0)
			{
				continue;
			}
			DeathItem d = toDeathItem(runes.getIntValue(type), amount);
			if (d != null)
			{
				out.add(d);
			}
		}
	}

	private DeathItem toDeathItem(int rawId, int quantity)
	{
		if (rawId <= 0 || quantity <= 0)
		{
			return null;
		}
		int id = itemManager.canonicalize(rawId);
		ItemComposition comp = itemManager.getItemComposition(id);
		long price = itemManager.getItemPrice(id);
		if (price <= 0)
		{
			// no GE value: the game falls back to the alch value ("Items Kept on Death")
			price = comp.getHaPrice();
		}
		return new DeathItem(id, comp.getName(), quantity, Math.max(0, price), comp.isTradeable());
	}
}
