# Primordial

A server-side Fabric mod for Minecraft 26.4. It adds seasons, body temperature and clothing, a wild that grows safer the longer you live in it, rare mobs worth hunting, and enchantments up to rank X. Players join with an unmodded vanilla client: no client mod or resource pack.

## What's in it

### Seasons

- Four seasons of 24 in-game days each, shared by the whole server and shown on the sidebar in the Overworld.
- Winter: −10 °C, outdoor crops stop growing, animals don't breed and more mobs spawn at night. Crops under a roof with light and heat nearby still grow.
- Spring brings fast crops and rain; summer is warm and dry; autumn gives a harvest bonus.
- Temperate biomes swap to seasonal variants (autumn leaves, snowfall, green spring grass) that vanilla clients render as is. Where a season's night reaches 0 °C it snows, lays snow and freezes still water; where it rains, snow players didn't place melts.

### Temperature, wetness and insulation

- Temperature is in °C. Body temperature follows what you feel: the environment (biome, season, time of day, weather, altitude, caves, water and nearby heat sources) after your clothing and wetness. The sidebar shows the felt temperature and your state.
- Five states: Freezing, Cold, Comfortable, Warm, Hot. Anything but Comfortable drains hunger faster; Cold and Freezing slow you; Hot slows attacks. A body at −28 °C gets vanilla's Freezing effect and cold damage; at 40 °C heat stroke blinds you and deals damage.
- Every biome has its own temperature, from −30 °C on Frozen Peaks to 30 °C in deserts and badlands.
- Armor has a climate role: each insulation point keeps 1 °C of cold out. Leather (50) keeps the cold out best; iron and diamond do for short trips. In heat, warm armor traps heat: leather in a summer desert means heat stroke. Gold and netherite shield from heat instead, 1 °C a point: fine in the desert, the Nether and next to lava. Heat sources warm the outside only up to 38 °C, so bare skin next to lava is Hot but not heat stroke.
- Rain, swimming and powder snow make you wet. Wet clothes insulate less, and Drenched clothes make you colder than none. Heat and shelter dry you off.
- Leather no longer cancels Freezing; insulation decides how long it lasts.

### Danger

- There are no mob levels. A chunk's danger falls as players spend time near it: an unvisited chunk is fully dangerous, and after 10 hours of play nearby it spawns only plain mobs.
- The area within 5 chunks of world spawn is always safe.
- The Nether and the End never fully settle.

### Mob rarity

- Naturally spawned mobs roll a rarity from the danger where they spawn: Common, Uncommon, Rare, Epic or Legendary. Mobs from spawners, eggs, breeding and commands stay Common.
- Rarity sets how many modifiers a mob has (Uncommon 1–2, Rare 3–4, Epic 5, Legendary 6). Its nameplate shows them, for example **Zombie** (Hasted, Regenerating, Vampiric).
- Rare and stronger mobs have more health and damage, give more XP and never despawn.
- 47 mob modifiers, including Brutal, Rapid, Sharpshooter, Fiery, Frostbitten, Vampiric, Venomous, Withering, Armored, Hulking, Regenerating, Shielded, Sunproof, Thorned, Blinking, Hasted, Leaping, Shrouded, Summoner, Volatile, Stunning, Rallying, Grievous, Warding, Enraging, Ethereal, Sundering, Healer, Volley, Bombardier, Stormcaller, Charged (a vanilla charged creeper), and vanilla's Infested, Oozing, Weaving and Wind Charged.

### Legendary mobs

- Six modifiers, six times the health, a boss bar for players within 48 blocks, and a generated name such as **Gorefang, the Hollow Maw**.
- They spawn only in the most dangerous chunks, at most one per 8×8-chunk region every 3 in-game days.
- A region holds at most 4 living Rare or stronger mobs.
- A Legendary always drops a book with at least one enchantment at rank X.

### Enchantments

- Every enchantment goes up to rank X, and an item holds up to 10. For vanilla enchantments, rank V works like vanilla's best.
- 38 Primordial enchantments come from the enchanting table, books and loot. They include Long Reach, Swift Strike, Reinforced, Tough, Vital, Fleet, Springy, Insulated, Quick Drying, Water Repellent, Vampiric, Venomous, Keen, Savage, Hasty, Smelting, Magnetic, Spiked, Parrying, Bountiful, Executing, Resilient, Permeable, Nightsight, Velocity, Stunning and Fire Protection, which replaces vanilla's. `/primordial enchantment <name>` shows what each one does at every rank.
- An item's name colour shows its rarity, from the sum of its enchantment ranks: Uncommon from 1, Rare from 10, Epic from 20, Legendary from 35. Books follow the same rule.
- Item lore shows what each Primordial enchantment does that the tooltip doesn't.

### Loot

- Rare mobs drop an enchanted book 10% of the time, Epic mobs 35%, Legendary mobs always. The book drops on the ground like any other drop. A player or their wolf must have hurt the mob.
- Mobs drop gear only the vanilla way, from what they wear. Vanilla drops are untouched, so gunpowder, bone and iron farms keep working.
- Chests in generated structures hold enchanted gear and books, better where it's more dangerous.

### Area fatigue

- Every kill lowers mob XP, Rare-and-stronger spawn chances and book drops by 10% within 32 blocks of where the mob spawned, for an hour. Ten kills in one spot bring them to zero.
- XP farms and Rare-mob farms stop paying, but farms still work for regular mob drops.

### Villager trades

- Villagers and wandering traders sell enchantments up to rank III, or lower where vanilla's top rank is lower. Higher ranks come from strong mobs, the enchanting table, chests and the anvil.

### Villager quests

- Every villager with a profession sells a Quest Book for 4 emeralds. It rolls a task from that profession when you carry it: a fletcher wants skeletons shot down, a cleric wants zombies splashed with Healing, a cartographer wants a jungle mapped, a fisherman wants tropical fish. 69 tasks across the 13 professions, all things to do rather than items to hand in.
- The book's lore tracks progress. A done book glows; right-click a villager of the same profession to turn it in for XP (a level's worth at Common) and emeralds.
- Tasks get bigger and harder as your XP level rises, and each rolls Common, Uncommon, Rare or Epic for bigger counts and rewards.
- At most three books at once. A book is gone the moment it leaves your inventory: dropped, put in a chest or any other slot, or when you die.

### Food

- Effort feeds more. Self-farming food (cooked chicken, golden carrots, melons, honey, baked potatoes) restores less; stews, pumpkin pie and cake restore more and add a few seconds of Regeneration. Rabbit stew is the best food.

### Wolves

- Wolf armor takes new enchantments that work on the wolf, such as Vital, Reinforced, Tough, Fleet, Savage and Vampiric.

### Broken items

- Items never break. At 0 durability they become **Broken**: they do nothing until repaired, and the grindstone refuses them.

### Ironman

- `/primordial ironman` (run twice to confirm, at level 1 or below) halves your max health. When you die, all your items are destroyed and all your XP is lost. Your name shows dark red. Only an operator can turn it off.

### Ores and Diamond Nuggets

- Furnaces turn ores and raw iron, gold and copper into one nugget instead of an ingot.
- Diamonds from ores and loot drop as Diamond Nuggets; nine craft into a diamond.
- Iron golems drop nuggets, smiths buy nuggets, iron gear costs three times the emeralds and enchanted diamond gear also costs diamonds (fewer than crafting it).
- The netherite upgrade takes a netherite block instead of an ingot.

### Quality of life

These can be turned off in `world.json` or `player.json`:

- Right-click harvests and replants crops.
- Day and night length in real minutes (10 each by default, as in vanilla).
- Anvil repairs cost no levels and add no prior-work penalty.
- The anvil never says "Too expensive!": costs stop at 39 levels.
- Double doors open together.
- Leaves decay instantly once no log holds them.
- Leaf litter is less common.
- Endermen don't pick up blocks, and sweet berry bushes don't hurt players.
- Sleeping doesn't clear the weather.
- Phantoms spawn in the night sky instead of from not sleeping.
- The Ender Dragon always drops an elytra.
- Elytra fly like creative mode: double-jump to fly. Rockets, bows, crossbows and tridents don't work in flight, and taking damage or attacking grounds you for 3 seconds.
- Dirt paths make you move 10% faster.

### Recipes and drops

- Crafting stairs gives 6 instead of 4.
- The stonecutter cuts every wood type: logs into planks, planks into stairs, slabs and fences, one for one.
- Logs craft into 4 wood instead of 3.
- Any stained glass, glass pane, terracotta, candle or concrete powder can be dyed another colour, one block at a time.
- Wool crafts into 4 string.
- Packed Ice crafts into 9 Ice, and Blue Ice into 9 Packed Ice.
- A Block of Quartz crafts back into 4 Nether Quartz.
- Chainmail armor is crafted from iron nuggets.
- Rotten flesh smelts into leather.
- Ender chests drop as themselves with any tool, no Silk Touch needed.
- Jungle leaves drop saplings twice as often.
- Rotten flesh, raw and cooked meat and fish, eggs and poisonous potatoes can be composted.

### Advancements

- 38 advancements in three new tabs (Survival, Frontier, Treasure), shown in the normal advancements screen. They teach each system as you meet it.

### Sidebar

- The scoreboard sidebar shows your temperature, wetness, insulation and, in the Overworld, the season and day. Each player sees only their own values.

## Install

1. **Back up your world.** See [World permanence](#world-permanence).
2. Install [Fabric Loader](https://fabricmc.net/use/server/) 0.20.1 or newer for Minecraft 26.4, on Java 25.
3. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `primordial-1.0.0.jar` in the server's `mods` folder.
4. Start the server. Primordial writes its config to `config/primordial/`.

## Config

Each system has its own file in `config/primordial/`:

| File | Contains |
|---|---|
| `primordial.json` | Which systems are on: danger, temperature, seasons, loot |
| `danger.json` | How fast chunks settle, the safe spawn area, Nether and End danger, Rare and stronger mob health and damage, Legendary rules |
| `rarity.json` | Rarity chances for mobs, item rarity by rank sum, XP multipliers |
| `mob_modifiers.json` | Each mob modifier's values, weight and the mobs it rolls on |
| `item_modifiers.json` | Each Primordial enchantment's values, weight and the items it rolls on. Values go from `min` at rank I to `max` at the top rank |
| `enchanting.json` | Top enchantment rank, enchantments per item, highest rank villagers sell |
| `loot.json` | Book drops, chest loot, area fatigue, ore nuggets |
| `combat.json` | Elements, resistances, stuns, Thorned and Vampiric caps |
| `temperature.json`, `insulation.json`, `biomes.json` | Temperature, wetness, Freezing, heat stroke, insulation points per item, temperature per biome |
| `armor.json` | Armor, toughness and durability per armor piece |
| `seasons.json` | Season length and seasonal effects |
| `player.json` | Ironman health, elytra flight, path speed |
| `hud.json` | Whether the sidebar shows by default |
| `world.json` | Harvesting, doors, leaves, griefing, phantoms, dragon elytra, day and night length, anvil rules |
| `quests.json`, `quest_pool.json` | Quest Book price and limit, rarity, rewards, and the tasks each profession gives |
| `food.json` | Hunger, saturation and Regeneration per food |

A file only needs the values you change; everything else uses the defaults, so updates bring in new defaults without touching your choices:

```json
{ "settle_hours": 20 }
```

Each file links to a JSON Schema in `config/primordial/schema/`, so editors such as VS Code show descriptions, ranges and autocomplete. A bad value logs a warning naming the file and key, and the default is used instead.

- `/primordial reload` applies changes without a restart. Its reply names the changes that need one: `enchanting.max_rank` and each item modifier's `weight`, `ranks` and `rolls_on`.
- `/primordial config` shows every value you've changed.

### Config editor

Open [`tools/config-editor/index.html`](tools/config-editor/index.html) in a browser. It works offline. Change values and **Export zip**; unzip it into `config/primordial/`. **Load folder** (or drag the folder onto the page) opens an existing config. Changed values are highlighted, with the default and a reset button next to them.

## Commands

| Command | Who | Does |
|---|---|---|
| `/primordial hud` | Everyone | Show or hide the sidebar |
| `/primordial enchantment <name>` | Everyone | What a Primordial enchantment does, and its value at each rank |
| `/primordial ironman` | Everyone | Become an Ironman. Run it twice to confirm |
| `/primordial ironman off <player>` | Operators | Turn Ironman off for a player |
| `/primordial give <players> diamond_nugget [count]` | Operators | Give Diamond Nuggets, which `/give` can't make |
| `/primordial reload` | Operators | Reload config |
| `/primordial config` | Operators | Show changed values |
| `/primordial debug ...` | Admins (level 3) | Inspect and set seasons, temperature, chunks, items and mobs |

Commands use vanilla permission levels; there are no permission nodes.

## Compatibility

- **Sidebar.** Primordial's sidebar uses the scoreboard sidebar slot, so it replaces vanilla `/scoreboard` sidebars and other mods' sidebars for players who have it shown. `/primordial hud` hides it per player; `hud.json` sets the default.
- **Map mods.** Seasonal biomes are real biomes stored in the chunks (`primordial:<biome>_spring`, `_autumn`, `_winter`), so BlueMap, Distant Horizons and similar tools render them under those ids.

## World permanence

Primordial permanently changes any world it runs in, and removing it later is not supported:

- Chunks store seasonal biomes, which are unknown without the mod.
- Items carry Primordial enchantments and data; mobs and players store Primordial data.
- Seasonal snow and ice stay where they are.

Back up the world before installing.

## Building from source

- `./gradlew build` builds the jar into `build/libs/` and runs the unit and game tests.
- Balance values live in `modifiers.xlsx`. `python tools/export_defaults.py` exports them to the built-in config in `src/main/resources/data/primordial/defaults/`; then run `python tools/config-editor/bundle.py` so the editor's schemas match.
- `python tools/generate_enchantments.py` writes an enchantment for each item modifier; run it after adding or renaming one.
- `python tools/generate_advancements.py` and `python tools/generate_season_biomes.py` write the advancement and seasonal biome data files.
- [`coredoc.md`](coredoc.md) is the full design document.
