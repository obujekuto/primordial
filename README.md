# Primordial

A server-side Fabric mod for Minecraft 26.4 that adds seasons, body temperature, regional mob levels, item and mob rarity, and a loot and shard economy. Players join with an unmodded vanilla client.

## Install

1. **Back up your world.** Primordial permanently changes any world it runs in: chunks store seasonal biomes, and items, mobs and players store Primordial data. Removing the mod later is not supported.
2. Install [Fabric Loader](https://fabricmc.net/use/server/) 0.20.1 or newer for Minecraft 26.4, on Java 25.
3. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `primordial-1.0.0.jar` in the server's `mods` folder.
4. Start the server. Primordial writes its config to `config/primordial/`.

## Config

Each system has its own file in `config/primordial/`:

| File | Contains |
|---|---|
| `primordial.json` | Which systems are on |
| `levels.json` | Zone levels per dimension, mob scaling, XP by level difference |
| `player.json` | Health range, XP curve, death penalty |
| `rarity.json` | Rarity chances for mobs and loot |
| `item_modifiers.json`, `mob_modifiers.json` | Each modifier's values, weight and the items or mobs it rolls on. Item modifiers are enchantments: their value goes from `min` at rank I to `max` at the top rank |
| `temperature.json`, `insulation.json` | Temperature, wetness, Freezing, heat stroke, insulation points per item |
| `armor.json` | Armor, toughness and durability per armor piece |
| `seasons.json` | Season length and seasonal effects |
| `loot.json` | Drops, shards, scrapping, area fatigue |
| `enchanting.json` | Lapis and repair costs, top enchantment rank, enchantments per item |
| `hud.json` | Zone banner and sidebar |
| `zone_names.json` | Words in zone names |

A file only needs the values you change; everything else uses the defaults, so updates bring in new defaults without touching your choices:

```json
{ "mob_health_per_level": 0.03 }
```

Each file links to a JSON Schema in `config/primordial/schema/`, so editors such as VS Code show descriptions, ranges and autocomplete. A bad value logs a warning naming the file and key, and the default is used instead.

- `/primordial reload` applies changes without a restart. Its reply names the changes that need one: `enchanting.max_rank` and each item modifier's `weight`, `ranks` and `rolls_on`. Zone size, bonus and level-curve changes apply to new zones after `/primordial zone rebuild`.
- `/primordial config` shows every value you've changed.

### Config editor

Open [`tools/config-editor/index.html`](tools/config-editor/index.html) in a browser. It works offline. Change values and **Export zip**; unzip it into `config/primordial/`. **Load folder** (or drag the folder onto the page) opens an existing config. Changed values are highlighted, with the default and a reset button next to them.

## Commands

| Command | Who | Does |
|---|---|---|
| `/primordial hud` | Everyone | Show or hide the sidebar |
| `/primordial enchantment <name>` | Everyone | What a Primordial enchantment does, and its value at each rank |
| `/primordial zone` | Everyone | The zone you're in and its level range |
| `/primordial ironman` | Everyone | Become an Ironman: dying sends you back to level 0. Run it twice to confirm |
| `/primordial ironman off <player>` | Operators | Turn Ironman off for a player |
| `/primordial reload` | Operators | Reload config |
| `/primordial config` | Operators | Show changed values |
| `/primordial zone rebuild` | Admins (level 3) | Work out every zone again, after changing zone settings |
| `/primordial debug ...` | Admins (level 3) | Inspect and set levels, zones, seasons, temperature, items and mobs |

## Compatibility

- **Sidebar.** Primordial's sidebar uses the scoreboard sidebar slot, so it replaces vanilla `/scoreboard` sidebars and other mods' sidebars for players who have it shown. `/primordial hud` hides it per player; `hud.json` sets the default.
- **Map mods.** Seasonal biomes are real biomes stored in the chunks (`primordial:<biome>_spring`, `_autumn`, `_winter`), so BlueMap, Distant Horizons and similar tools see and render them under those ids.
- **Permissions.** Commands use vanilla permission levels; there are no permission nodes.

## Development

- `./gradlew build` builds the jar into `build/libs/` and runs the unit and game tests.
- Balance values live in `modifiers.xlsx`. `python tools/export_defaults.py` exports them to the built-in config in `src/main/resources/data/primordial/defaults/`.
- `python tools/generate_enchantments.py` writes an enchantment for each item modifier; run it after adding or renaming one.
- `python tools/generate_advancements.py` and `python tools/generate_season_biomes.py` write the advancement and seasonal biome data files.
- After changing config code, run `./gradlew build` and then `python tools/config-editor/bundle.py` so the editor's embedded schemas match.
