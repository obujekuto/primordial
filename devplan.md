# Primordial: Development Plan

How to build what [coredoc.md](coredoc.md) describes. Each milestone is small enough to be one coding task (one branch, one pull request) and ends with something testable on a vanilla client.

**Status (2026-12-21):** M0–M21 are built. The redesign below then removed levels, zones and shards, and later rounds built the rest of today's game: enchantments ranked I–X with `primordial:` copies of vanilla's, elements, the one-stat climate model, villager quests, patrols, food and the Killer Bunny. Milestones M3–M6, M12 and M19 describe the old level system and are kept as history. Changes agreed on the sheet but not built yet go in [updates.md](updates.md).

## Ground rules

- **Target:** Minecraft 26.4, Fabric Loader 0.20.1, Fabric API 0.169.4+26.4, Java 25, Gradle 9.8 (as in the repo today).
- **Server-side only.** Every feature must work with an unmodded vanilla client. Singleplayer works too, because the integrated server runs the same code. Nothing may need a client mod or resource pack.
- **Mojang names.** 26.x jars are unobfuscated and the template already uses Mojang class names (`Identifier`, `ServerPlayer`). Code, docs and mixins use those names.
- **Everything configurable.** No gameplay number is hardcoded; it comes from the config system (milestone 1) with one set of built-in defaults.
- **Prefer Fabric API events and data-driven files** (datapack JSON, attachments, item components) over mixins. Use a mixin only where no event exists, keep each one small, and name it after its target class.
- **Each milestone** comes with automated tests where the logic allows, a manual check on a vanilla client, and an entry in this file when it's done.

## How testing works

| Kind | Used for | How |
|---|---|---|
| **Unit tests** (JUnit 5) | Pure logic: formulas, config layering, zone flood fill on fake biome grids, XP curves, modifier rolls | `./gradlew test`, runs in CI |
| **Game tests** (Fabric GameTest API) | Behaviour inside a real server: mob spawns with a level, item breaks into Broken, grindstone gives fragments, temperature changes in a structure | `./gradlew runGametest`, headless server, runs in CI |
| **Manual check** | Anything a player sees: banners, sidebar, nameplates, advancement toasts, smithing table behaviour | `./gradlew runServer` and join with a **vanilla** 26.4 client |
| **Debug commands** | Inspecting state while testing | `/primordial debug ...` (added in milestone 2 and extended by every milestone) |

The GitHub Actions workflow already builds on every push; milestone 0 adds unit tests and game tests to it.

## Package layout

One Gradle module, split by system. Each system package owns its config section, data, events and commands, and only talks to other systems through small public services.

```
obujekuto.primordial
├── Primordial.java              entrypoint: loads config, registers every system in order
├── core/                        shared plumbing
│   ├── config/                  JSON loading, defaults and overrides, validation, schema export
│   ├── data/                    attachment types (player, mob, chunk, item)
│   └── command/                 /primordial root command, reload, config, inspect, debug
├── player/                      Ironman, elytra flight, path speed
├── rarity/                      rarity tiers, modifier definitions and roll tables shared by items and mobs
├── item/                        Primordial enchantments, vanilla copies (VanillaRanks), elements, lore, Broken items, armor stats
├── mob/                         danger, mob rarity, mob modifiers and abilities, nameplates, Legendary mobs, stuns, Killer Bunny
├── loot/                        enchanted books and gear, area fatigue, kill rules, Diamond Nuggets, trades
├── enchanting/                  top rank and enchantments per item
├── temperature/                 environment temperature, body temperature and states, insulation, wetness, heat sources
├── season/                      calendar, crop and breeding rules, seasonal biome swapping, melting
├── terrain/                     Beta 1.7.3 terrain in the Overworld
├── quest/                       Quest Books, task types and progress
├── patrol/                      pillager patrol composition
├── food/                        food values
├── world/                       world rules (harvesting, doors, leaves, phantoms, day length)
├── hud/                         per-player sidebar
├── advancement/                 criteria granted from code
└── mixin/                       mixins only, in sub-packages named after the system they serve
```

Resources:

```
src/main/resources/
├── fabric.mod.json
├── primordial.mixins.json
└── data/primordial/
    ├── defaults/                built-in default values (exported from modifiers.xlsx)
    ├── worldgen/biome/          seasonal biome variants (generated)
    ├── worldgen/                Beta terrain: noise settings, density functions and caves
    ├── tags/                    biome and item tags, including the variants
    ├── advancement/             the three advancement tabs and recipe book unlocks (generated)
    ├── loot_table/              loot injections
    └── recipe/                  chainmail and Diamond Nugget recipes
```

Generated data comes from Python scripts in `tools/`: `export_defaults.py` (defaults from the sheet), `generate_enchantments.py`, `generate_advancements.py` and `generate_season_biomes.py`. Their output is never edited by hand.

## Milestones

Each milestone lists what it needs first, what it delivers, how it is checked, and its main risk. Milestones on the same line of the dependency map can be built in any order.

```
M0 → M1 → M2 ─┬→ M3 → M4 → M5
              │         └→ M6 → M7, M8
              ├→ M9 → M10 → M11 → M12
              ├→ M13 → M14 → M15
              └→ M16 → M17 → M18
M19 (pets) after M6 · M20 (advancements) after the systems it covers · M21, M22 last
```

### M0. Project cleanup

- **Needs:** nothing.
- **Delivers:** remove the template's client entrypoint, client mixin and example mixin; move the data generator entrypoint into the main source set; fill in `fabric.mod.json` (name, description, author, links, license); add JUnit 5 and the Fabric GameTest setup; extend the CI workflow to run both; `/primordial` root command that prints the version.
- **Check:** `./gradlew build test runGametest` passes locally and in CI; `runServer` starts and a vanilla client can join.
- **Risk:** low.

### M1. Config system

- **Needs:** M0.
- **Delivers:** one JSON file per system in `config/primordial/`; two layers (built-in defaults → server overrides); range checking with clear warnings and fallback; JSON Schema export; `/primordial reload` and `/primordial config`; `config_version` with a migration hook. Also the script that exports `modifiers.xlsx` to the default files.
- **Check:** unit tests for layering, missing files, bad values and unknown keys; a reload test.
- **Risk:** low. Keep the config classes plain records so the editor and schema stay simple.

### M2. Data storage and debug tools

- **Needs:** M1.
- **Delivers:** persistent attachments for players (temperature, wetness, discovered zones), mobs (level, rarity, modifiers) and chunks (zone id, season stamp); item data in the `custom_data` component with read/write helpers; `/primordial debug` to view and set them.
- **Check:** game test that values survive saving and reloading a chunk and the server.
- **Risk:** low. Decide the data layout once here; later milestones only add fields.

### M3. Mob levels (simple)

- **Needs:** M2.
- **Delivers:** level from the distance curve per dimension; level rolled once at spawn and stored; health and damage scaling from level 2 up; harmless neutrals get health only; nameplate "Level N Name".
- **Check:** unit tests for the curve; game test spawning mobs at set coordinates and reading their attributes; manual look at nameplates.
- **Risk:** catching every spawn path (natural, spawner, spawn egg, summon, breeding, conversion such as zombie → drowned). Use the entity-load event plus a "level assigned" flag rather than hooking each path.

### M4. Leveling zones

- **Needs:** M3.
- **Delivers:** biome sampling on a chunk grid from the world generator's biome source; flood fill with size limits; edge-biome and small-patch merging; range from nearest/farthest distance with 3–8 level width and banding; depth bonus; zone cache in world data; mobs roll their level in the zone range; `/primordial zone` shows the zone you're in.
- **Check:** unit tests on fake biome grids (rivers, tiny patches, huge oceans, banding); game test that zones are identical after deleting the cache; timing test: computing zones for a 32×32-chunk area must stay under a few milliseconds per chunk.
- **Risk: high.** The world generator gives biomes at any height, but the surface height of ungenerated chunks isn't known cheaply. Plan: sample at sea level and use the vanilla surface-height estimate only for mountains; compare against generated chunks in a test world and accept small differences. Spread zone work over ticks so exploring never lags.

### M5. HUD: sidebar and zone banner

- **Needs:** M4 (zone data), M2.
- **Delivers:** per-player sidebar sent through scoreboard packets (Temperature, Wetness, Insulation, Level, Zone, Season lines, filled in as later milestones land); hide/show command; zone banner as title and subtitle with danger colors, delay and cooldown; gold "Discovered" title.
- **Check:** manual check with two vanilla clients: each sees only their own values; banner doesn't repeat along a border.
- **Risk:** medium. A packet-only sidebar must be resent after dimension changes and respawns, and must not fight with vanilla `/scoreboard`. Keep it in one class that owns all sidebar packets.

### M6. Player health and XP

- **Needs:** M3 (mob levels), M1.
- **Delivers:** max health from XP level (20 → 40); custom XP curve after level 30; mob XP scaling; XP by level difference (gray mobs); death keeps level but loses progress. Wounded was dropped.
- **Check:** unit tests for the XP curve against vanilla's numbers up to 30; game tests for XP from kills at different level differences; manual check that the XP bar and hearts look right on a vanilla client.
- **Risk:** medium. The vanilla client draws the XP bar from its own copy of the vanilla curve. Changing the curve server-side can make the bar's fill wrong above level 30. Plan: send progress as a value that the vanilla bar displays correctly, and test with a real client early.

### M7. Enchanting and anvils

- **Needs:** M6.
- **Delivers:** enchanting costs 20/40/60 Lapis and no levels; anvil repairs cost 3× materials and no levels; level requirements still apply.
- **Check:** game tests for costs; manual check of both screens on a vanilla client.
- **Risk: high.** The vanilla client shows level costs and Lapis counts itself and greys out options it thinks you can't afford. The server decides the result, but the screen may show wrong numbers. Plan: test what the client displays first, then decide whether to keep a "minimum level" display that matches, or explain costs in the item tooltip and chat.

### M8. Broken items

- **Needs:** M2.
- **Delivers:** items stop at 0 durability instead of breaking; [Broken] name tag and lore; no armor, attributes, insulation, modifiers or tool speed while Broken; bows and crossbows can't fire; grindstone refuses Broken items; repairing restores them.
- **Check:** game tests for each item type; manual check that the vanilla client shows the item correctly and doesn't play the break effect.
- **Risk:** medium. Several code paths damage items. Hook the single damage method all of them use, and test armor, tools, weapons, shields, elytra and fishing rods.

### M9. Rarity and item modifiers

- **Needs:** M2, M1.
- **Delivers:** rarity tiers; item modifier pool from config with compatibility; rolling with item level deciding strength; vanilla attribute modifiers where possible; lore lines for custom effects; rarity name colors.
- **Check:** unit tests for rolling (no duplicates, Epic = exactly 5, only compatible modifiers); game test that attributes apply when equipped and not when Broken.
- **Risk:** low.

### M10. Custom item effects

- **Needs:** M9.
- **Delivers:** the item modifiers that need code: Vampiric, Freezing, Fiery, Powerful, Quickdraw, Durable, Insulated, Waterproof, Quick-drying (the last three are read by M13–M14).
- **Check:** one game test per effect.
- **Risk:** medium. Quickdraw changes bow timing that the vanilla client animates itself; may need to drop or redesign it after testing.

### M11. Mob modifiers

- **Needs:** M3, M9 (shared rarity).
- **Delivers:** mob rarity rolls by level; modifier pools with compatibility; attribute modifiers; on-hit effects; nameplate modifier list. Then one small task per custom behaviour (Blinking, Summoner, Volatile, Shrouded, Sharpshooter, Rapid, Charged, Sunproof, Thorned).
- **Check:** game tests per modifier; manual look at nameplates.
- **Risk:** medium for the behaviours that change AI (Blinking, Rapid). Split them into separate tasks so they don't block the rest.

### M12. Loot, area fatigue, shards and scrapping

- **Needs:** M9, M11, M6 (XP for fatigue).
- **Delivers:** chest loot injection with rarity by zone; very rare mob drops; area fatigue for drops and kill XP; shard items (plain item with the shard's `item_model`); shard drops by mob level band; gray-mob and player-kill rules; applying shards; grindstone scrapping into fragments and whole-shard chance; fragment → shard recipe.
- **Check:** game tests for drop rules, fatigue decay and scrapping odds over many rolls; manual check of shard application on a vanilla client.
- **Risk: high** for applying shards in the **smithing table**. The vanilla client only lets items into the template slot if the server's recipe data says they're templates. Plan: spike this first (half a day). If it can't be made to work cleanly, use the crafting-grid fallback that's already in the design.

### M13. Temperature core

- **Needs:** M2, M1.
- **Delivers:** environment temperature (biome, time, weather, altitude, underground, heat sources, water); body temperature; states and their effects; insulation points per piece; sidebar Temperature line with colors.
- **Check:** unit tests for the formula; game tests in small test structures (next to a campfire, in water, underground).
- **Risk:** performance. Update each player once per second, cache heat-source scans, and measure with many players.

### M14. Wetness

- **Needs:** M13.
- **Delivers:** wetness gain and drying; the insulation multiplier; Waterproof and Quick-drying; sidebar line.
- **Check:** game tests for rain, swimming, powder snow and drying by a fire.
- **Risk:** low.

### M15. Freezing, heat stroke and damage

- **Needs:** M14.
- **Delivers:** vanilla Freezing effect from cold; insulation replaces the leather rule; Freezing mob modifier hooks; heat stroke with Blindness, delay, scaling damage capped at fire damage; one damage controller that never doubles up with fire, lava or vanilla freezing.
- **Check:** game tests for each damage rule, including standing in fire while overheated.
- **Risk:** medium. The leather rule lives in vanilla code; it needs a small mixin, tested against powder snow too.

### M16. Seasons: calendar and rules

- **Needs:** M13.
- **Delivers:** season clock (24 days each, saved with the world); temperature offsets; crops stop outdoors in winter (25% on Casual); greenhouses (roof, light, heat); breeding rules; extra winter spawns; Season line on the sidebar; optional seasonal day length (off).
- **Check:** game tests for crop growth inside and outside a greenhouse; `/primordial debug season` to jump seasons.
- **Risk:** low.

### M17. Seasonal biome variants

- **Needs:** M16, M4 (zones must read base biomes).
- **Delivers:** generated variant biomes for temperate biomes (colors, temperature, precipitation, spawns); biome tags and the Adventuring Time fix; chunk biome swapping spread over ticks; lazy conversion of unloaded chunks by season stamp; resending biome data to nearby players.
- **Check:** manual: watch a forest change to winter on a vanilla client with snowfall; game test that every variant is in the right tags; timing test of a full swap with 50 players' worth of loaded chunks.
- **Risk: highest in the project.** Unknown biomes break worlds if the mod is removed (accepted, coredoc section 18); world generation must keep using base biomes; vanilla features that check biomes by key (structures, spawns, `/locate`) must be checked one by one. Spike first: one biome, one season, one swap.

### M18. Snow and melting

- **Needs:** M17.
- **Delivers:** snow layers and ice at the start of winter; melting of non-player snow and ice in spring; both spread over ticks around players.
- **Check:** manual check over a season change; game test that player-placed snow is never melted.
- **Risk:** medium. Tracking "placed by a player" needs a cheap per-chunk record.

### M19. Pets

- **Needs:** M6.
- **Delivers:** tamed mobs keep their level, earn XP from kills and assists, level up to 80, and show their level in their name.
- **Check:** game test with a wolf assisting kills.
- **Risk:** low.

### M20. Advancements

- **Needs:** the systems each advancement covers; can be built tab by tab.
- **Delivers:** the three tabs (55 advancements) from data generation; criteria granted from code.
- **Check:** game tests that each code-granted advancement fires; manual look at the tabs on a vanilla client.
- **Risk:** low.

### M21. Editor and docs

- **Needs:** M1 and most systems.
- **Delivers:** the single-page config editor in `tools/config-editor/`; README with install, backup warning, config guide and compatibility notes. Difficulty presets were dropped.
- **Check:** editor round-trip (load → change → export → server loads it).
- **Risk:** low.

### M22. Balance and playtest

- **Needs:** everything.
- **Delivers:** a playtest world, a checklist per system, and tuned defaults written back to the sheet.
- **Risk:** design rather than code.

## The redesign

After M0–M22 the game dropped levels. What changed, in order:

1. **Levels, zones and shards out.** Mob, player, item and pet levels, zones and zone names, shards, fragments and scrapping are gone; health, XP, enchanting and anvils are vanilla again. Old saves still load: unknown stored fields are ignored. Ironman keeps its dark red name, and now means half max health and losing all XP on death.
2. **Books and rarity by rank sum.** Rare and stronger mobs drop enchanted books (sometimes); an item's or book's rarity follows the sum of its enchantment ranks.
3. **Danger.** Danger rises with distance from world spawn and falls as players spend time in a chunk (vanilla's inhabited time); the spawn area is always safe. Vanilla's regional difficulty follows it. Danger drives rarity chances and modifier strength. Strict area fatigue, Rare and stronger mobs never despawn, and spawner, egg, bred and command mobs never roll a rarity.
4. **Wolves.** Wolf armor takes enchantments that work on the wolf.
5. **Legendary mobs.** A boss bar, a generated name, a guaranteed drop, and per-region limits so reloading chunks can't farm them.

## Biggest risks, in order (from the original plan)

1. **Seasonal biome variants (M17).** Most moving parts and the most vanilla code that reads biomes. Spike early, even before M16 is finished.
2. **Zone computation (M4).** Surface height for ungenerated chunks and keeping it fast.
3. **Shards in the smithing table (M12).** May not work on vanilla clients; the crafting-grid fallback is ready.
4. **Enchanting and anvil screens (M7).** The vanilla client draws costs itself.
5. **XP bar above level 30 (M6).** The vanilla client assumes the vanilla curve.

All five were dealt with; 2, 3 and 5 went away with the redesign.

## How the coding work runs

- Each milestone is a branch and a pull request on GitHub. CI builds and runs the tests.
- Running the server and game tests needs the Fabric and Mojang download servers, so builds run on the developer's PC (through Gradle, no IDE needed) or in GitHub Actions.
- IntelliJ isn't required. It's useful for debugging with breakpoints, but everything in this plan can be done with Gradle commands.
