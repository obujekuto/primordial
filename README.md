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
| `primordial.json` | Preset (`casual`, `standard` or `hardcore`) and which systems are on |
| `levels.json` | Zone levels per dimension, mob scaling, XP by level difference |
| `player.json` | Health range, XP curve, death penalty, Wounded |
| `rarity.json` | Rarity chances and modifier counts |
| `item_modifiers.json`, `mob_modifiers.json` | Each modifier's values, weight and the items or mobs it rolls on |
| `temperature.json`, `insulation.json` | Temperature, wetness, Freezing, heat stroke, insulation points per item |
| `seasons.json` | Season length and seasonal effects |
| `loot.json` | Drops, shards, scrapping, area fatigue |
| `enchanting.json` | Lapis and repair costs |
| `hud.json` | Zone banner and sidebar |
| `zone_names.json` | Words in zone names |

The preset sets every value. A file only needs the values you change; everything else comes from the preset, so updates bring in new defaults without touching your choices:

```json
{ "mob_health_per_level": 0.03 }
```

Each file links to a JSON Schema in `config/primordial/schema/`, so editors such as VS Code show descriptions, ranges and autocomplete. A bad value logs a warning naming the file and key, and the preset value is used instead.

- `/primordial reload` applies changes without a restart.
- `/primordial config` shows the preset and every value you've changed.

### Config editor

Open [`tools/config-editor/index.html`](tools/config-editor/index.html) in a browser. It works offline. Pick a preset, change values, and **Export zip**; unzip it into `config/primordial/`. **Load folder** (or drag the folder onto the page) opens an existing config. Changed values are highlighted, with the preset value and a reset button next to them.

## Commands

| Command | Who | Does |
|---|---|---|
| `/primordial hud` | Everyone | Show or hide the sidebar |
| `/primordial reload` | Operators | Reload config |
| `/primordial config` | Operators | Show the preset and changed values |
| `/primordial debug ...` | Operators | Inspect and set levels, zones, seasons, temperature, items and mobs |

## Development

- `./gradlew build` builds the jar into `build/libs/` and runs the unit and game tests.
- Balance values live in `modifiers.xlsx`. `python tools/export_defaults.py` exports them to the built-in config in `src/main/resources/data/primordial/defaults/`.
- `python tools/generate_advancements.py` and `python tools/generate_season_biomes.py` write the advancement and seasonal biome data files.
- After changing config code, run `./gradlew build` and then `python tools/config-editor/bundle.py` so the editor's embedded schemas match.
