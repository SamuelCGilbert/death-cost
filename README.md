# Death Cost

A RuneLite plugin that shows the **real coins a death costs right now**, with the gear and inventory you have, where you're standing. Use it to choose between your best gear and safer gear.

"Real" means the coins actually gone after you die and get your items back as cheaply as the game allows:

| Where you die | What the plugin counts |
|---|---|
| Most places (grave) | The grave fee if you get back within 15 minutes. Death's Office's 5% fee is shown next to it. |
| Bosses with an Item Retrieval Service | The service's flat fee (Vorkath 100k, Hespori 25k, ...), or nothing if every item is kept. |
| DT2 bosses, Yama, Fortis Colosseum, Doom of Mokhaiotl, Maggot King, Fractured Archive | The grave fee, with the 75% learner discount applied automatically while your count is below the threshold. The plugin reads the same counts the game's own fee script uses (Yama kills, Colosseum waves cleared, Doom levels, ...), so there's nothing to set up. |
| Wilderness or PvP world, killed by a player | Every unprotected tradeable at GE value, plus repairs for broken untradeables (fire cape 150k, avernic defender 600k, ...), 500k per mangled locked item, and the rebuy price of quest rewards like barrows gloves. |
| Safe deaths (Inferno, Fight Cave, CoX, NMZ, Pest Control, LMS, Soul Wars, ...) | 0. |

It also handles: the 3 kept items (0 when skulled), Protect Item (+1, not on high-risk worlds), items that are always kept (bonds, giantsoul amulet, locked `(l)` items in PvM, ...) or always lost (looting bag, clue box, rune pouch in PvP, ...), ironman discounts (50% on grave and Death's Office fees), ultimate ironmen (keep nothing; free death pile; Zulrah always free), Zulrah's free retrieval below 50 kills, and ToB Entry Mode / ToA death invocations (set in the config).

When a number is an estimate it shows a `~` and the side panel says why.

## What you see

- **Side panel** (gravestone icon):
  - **Search** for a boss or place while gearing up. Fuzzy matches appear as you type (`vork`, `gg`, `tob`, `zuk`, `blue moon`, `callisto`). Every hiscore boss is listed, plus sub-boss names like Dusk, Rex or Verzik. Click a result or use Up, Down and Enter. Escape clears the search. **Back to here** shows the live cost and returns to your location.
  - The large number is the cost with your current gear and prayer. Hover for the exact coin amount. The orange underline marks your current **Protect Item** setting. In PvP areas the two totals compare player and monster kills. The breakdown, prayer comparison and items follow the player kill.
  - **Items** are grouped by what happens to them. Hover an icon to see the name, quantity and value. Repair and buyback groups show what you'll pay.
  - Expand **Rules and notes** for special cases, how to get items back, and what's estimated or missing.
  - **Getting back** is the recovery plan: where your items would end up (your grave, a grave outside the instance, or the boss's retrieval NPC), where you respawn, and the teleports and items the trip needs. It uses the [Shortest Path](https://github.com/Skretzo/shortest-path) plugin, so install that from the Plugin Hub to see the route. For a searched boss it uses where that boss's grave or retrieval point is; otherwise it uses where you stand. A grave that's still up takes the new items, so the plan goes there. Spots marked "about here" are near the real spot (the boss area or its entrance).
- **After a death** the plugin points Shortest Path at your grave, using the game's own grave marker (so it finds graves that land outside an instance), or at the retrieval NPC. The route clears itself when the grave is gone or you reach the NPC, unless you've set a different route since.
- **Overlay** (top left, off by default): the same summary on screen for where you stand. In the Wilderness it shows both "if a player kills you" and "if a monster kills you".

## Settings

| Setting | Default | What it does |
|---|---|---|
| Show overlay | off | Show the box on screen. |
| Hide when free | off | Hide the box when dying here costs nothing. |
| Show breakdown | on | List the fees and losses that make up the cost. |
| Compare Protect Item | on | Also show the cost with Protect Item switched. |
| Show Death's Office cost | on | Also show the Death's Office fee for grave deaths. |
| Side panel | on | Add the side panel. |
| Recovery plan | on | Show the Getting back section (needs Shortest Path). |
| Guide me after a death | on | After a death, set Shortest Path's route to your grave or retrieval point. |
| ToB: Entry Mode | off | Theatre of Blood Entry Mode (free retrieval). |
| ToA: death invocations | off | Your raid has a limited-attempts invocation, so a team wipe costs up to 500k. |

## Not modelled (yet)

Food and potions in supply piles, charges inside charged items, ornament kits and untradeable attachments, the cost of rebuilding a slayer helmet lost in PvP, items already sitting in a deathbank (an unsafe death deletes them; the plugin reminds you), Deadman and seasonal worlds, The Mimic location detection (pick it in the search), the wiki's note that untradeables stay with you in instances without a retrieval service, and Clan Wars. Stacks are valued as one item for fees; the wiki only implies this. The Revenant Caves 100k entry fee you pay again after dying there. Recovery spots for Duke Sucellus and Obor have no map tile yet, so they show no route. Shortest Path plans the route with what you carry now; the plan warns when a teleport item it uses would be in the grave, but can't see your bank beyond what Shortest Path last saw. A death with an earlier grave still up loses the learner discount (the game's fee script skips it when graves merge); the plugin says so but can't know about your grave.

## For other plugins

Plugin Hub plugins can't call each other's classes, so Death Cost answers requests on RuneLite's `EventBus` with `PluginMessage`. Nothing happens if Death Cost isn't installed: you simply get no reply.

**Request**: namespace `deathcost`, name `estimate`.

```java
Map<String, Object> data = new HashMap<>();
data.put("requestId", "loadout-42");          // echoed back so you can match the reply
data.put("source", "Loadout Lab");            // echoed back as "target"
data.put("items", List.of(                    // optional; leave it out to use what the player carries now
	Map.of("id", ItemID.TWISTED_BOW, "quantity", 1),
	Map.of("id", ItemID.DRAGON_ARROW, "quantity", 500)));
data.put("monster", "Vorkath");               // optional; or "location"; default: where the player is
eventBus.post(new PluginMessage("deathcost", "estimate", data));
```

`items` can also be a `List` of item IDs (quantity 1 each) or a `Map` of ID to quantity. Noted IDs are fine.

Optional fields; anything left out comes from the player's current state:

| Field | Type | Meaning |
|---|---|---|
| `location` | String | A name from `Location.java`, e.g. `VORKATH`, `"Theatre of Blood"`, `"Phosani's Nightmare"`, `INFERNO`, `DEFAULT` (a normal grave death), `CURRENT`. An unknown name gives an error reply. Naming a place clears the current Wilderness level and PvP-world state. |
| `monster` | String | Pick the location by the monster you fight, e.g. `"TzKal-Zuk"` (Inferno), `"Verzik Vitur"` (ToB), `"Vardorvis (Awakened)"`, `"Vorkath"`. A monster with no special death rules gives a normal grave death, not an error. `location` wins if both are given. |
| `regionId` | int | Pick the location by map region instead. |
| `source` | String | Your plugin's name; it comes back as `target` so you can ignore replies meant for others. |
| `wildernessLevel` | int | 0 outside the Wilderness. |
| `pvpWorld`, `highRisk` | boolean | Dangerous area of a PvP world / high-risk world. |
| `killedByPlayer` | boolean | Default: true in the Wilderness and PvP areas (the costly case), and the reply then also has `ifKilledByMonster`. |
| `skulled`, `protectItem` | boolean | If `skulled` is left out and `items` has an amulet of avarice or cape of skulls, you count as skulled (they skull you while worn). |
| `accountType` | String | `NORMAL`, `IRONMAN`, `ULTIMATE_IRONMAN`, `HARDCORE_IRONMAN`, `GROUP_IRONMAN`, `HARDCORE_GROUP_IRONMAN`, `UNRANKED_GROUP_IRONMAN`. |
| `killCount` | int | Kill count for learner discounts and Zulrah. Default: the player's count for that place, read from the game. |
| `toaDeathInvocations`, `tobEntryMode` | boolean | |

**Reply**: namespace `deathcost`, name `estimateResult`, posted on the client thread:

| Field | Type | Meaning |
|---|---|---|
| `version` | int | `1`. |
| `requestId`, `target` | Object | Your `requestId` and `source`. |
| `ok` | boolean | `false` with an `error` string when the request was bad. |
| `totalCost` | long | Coins actually lost. |
| `withProtectItem`, `withoutProtectItem` | long | The same death both ways. |
| `ifKilledByMonster` | long | Only when the main estimate is a PvP death that a monster kill would change. |
| `context` | String | e.g. `"Vorkath (retrieval 100k)"`. |
| `kind` | String | `SAFE`, `GRAVE`, `RETRIEVAL`, `RETRIEVAL_TIERED`, `ALWAYS_PVP`. |
| `pvp`, `estimate` | boolean | `estimate` is true when part of the total is an estimate. |
| `keptSlots`, `riskedValue` | int, long | Items kept, and the value of everything not kept. |
| `breakdown`, `alternatives` | List of Map | `label` (String), `coins` (long), `estimate` (boolean). |
| `items` | List of Map | `id`, `name`, `quantity`, `fate` (`KEPT`, `ALWAYS_KEPT`, `GRAVE`, `GROUND`, `DEATHBANK`, `TO_KILLER`, `BROKEN`, `MANGLED`, `DESTROYED`, `REBUY`, `DELETED`), `value`, `cost`. |
| `notes` | List of String | Plain-English caveats. |
| `specialCases` | List of Map | `title`, `detail` (what happens and how to get the items back), `items` (List of String). |

Death Cost posts `deathcost` / `ready` (`{"version": 1}`) when it starts, and again whenever it gets `deathcost` / `ping`, so you can tell whether it's installed.

```java
@Subscribe
public void onPluginMessage(PluginMessage m)
{
	if ("deathcost".equals(m.getNamespace()) && "estimateResult".equals(m.getName())
		&& "loadout-42".equals(m.getData().get("requestId")))
	{
		long cost = ((Number) m.getData().get("totalCost")).longValue();
	}
}
```

## Building and testing

```
./gradlew test       # engine, API and wiring tests
./gradlew run        # RuneLite with Death Cost built in (developer mode)
./gradlew shadowJar  # build/libs/death-cost-<version>-all.jar
```

The death rules live in `src/main/java/com/deathcost/engine/` and have no client code, so they're covered by plain unit tests.

## Keeping the rules current

RuneLite's old Items Kept on Death plugin was removed in 2020 partly because its hand-written tables went stale. Death Cost guards against that in four ways:

- **Source drift check** (`.github/workflows/source-drift.yml`, weekly): `scripts/check-sources.py` compares the wiki pages the rules come from, and the game's own client scripts for grave discounts (decompiled from every cache update in [Joshua-F/osrs-dumps](https://github.com/Joshua-F/osrs-dumps)), with the versions pinned in `sources.json`. When any of them changes it opens an issue with links to each diff. After the code is checked and updated, `scripts/check-sources.py --update` pins the new versions.
- **Weekly build against the newest RuneLite** (`.github/workflows/build.yml`): `build.gradle` uses `latest.release`, so a RuneLite API change that breaks the plugin fails the build.
- **Every hiscore boss is searchable**: a test checks the panel search against RuneLite's list of hiscore bosses. When Jagex adds a boss and RuneLite adds it to that list, the weekly build fails until the boss's death rules are checked on the wiki and it is added.
- **Every boss has a recovery spot**: a test fails when a place in the search has no recovery spot or stated reason.
- **Values read from the game where possible**: the grave's location after a death comes from the game's own world map marker; learner-discount counts come from the same varps the game's fee script reads, and prices come from RuneLite's GE data, so neither can go stale.

## Credits

- Rules and fees: the [Old School RuneScape Wiki](https://oldschool.runescape.wiki/) pages Death, Grave, Death's Office, Item Retrieval Service, Items Kept on Death, (broken), (mangled), (l), Perdu, Wilderness, PvP world, Minigames, Ultimate Ironman Mode, Cape of Accomplishment and the bosses' death mechanics sections, read 2026-12-27; the retrieval NPC pages and boss location data, read 2026-12-29. Item IDs from the wiki's item data.
- Learner-discount areas and counts: the game's clientscript `gravestone_generic_fee_modifiers`, as decompiled in [Joshua-F/osrs-dumps](https://github.com/Joshua-F/osrs-dumps).
- [Grave Cost](https://github.com/jason-r-taylor/grave-cost) by jason-r-taylor, and [Asset Manager](https://github.com/Philosoranen/asset-manager) by Philosoranen, both BSD-2: the first plugins to put grave, Death's Office and deathbank fees in RuneLite. Death Cost writes its own rules from the wiki but owes the idea to them.
- [Shortest Path](https://github.com/Skretzo/shortest-path) by Skretzo and contributors (BSD-2): the routes, through its plugin-message API; respawn tiles and varbits, and boss entrance tiles (its "Evil Eye" teleport landings), from its data files.
- Grave marker and death tile: the game's clientscript `worldmap_transmitdata` and varp `gravestone_creation_death_coord`, as decompiled in osrs-dumps.
- [RuneLite](https://github.com/runelite/runelite) (BSD-2): map region IDs from the Discord plugin, and ideas from the old Items Kept on Death plugin (removed in 2020).

## License

BSD 2-Clause. See [LICENSE](LICENSE).
