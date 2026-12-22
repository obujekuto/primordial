# Primordial

A server-side Fabric mod for Minecraft 26.4. It adds seasons, body temperature and clothing, a wild that grows safer the longer you live in it, rare mobs worth hunting, and enchantments up to rank X. Players join with an unmodded vanilla client: no client mod or resource pack.

## What's in it

### Seasons

- Four seasons of 24 in-game days each, shared by the whole server and shown on the sidebar in the Overworld.
- Winter: −10 °C, outdoor crops stop growing, animals don't breed and more monsters spawn at night. Crops under a roof with light and heat nearby still grow.
- Spring grows crops faster and sometimes gives twins when animals breed; summer is +10 °C; autumn gives a harvest bonus. Spring and autumn rain more often.
- Temperate biomes swap to seasonal variants (autumn leaves, snowfall, green spring grass) that vanilla clients render as is. Taigas and windswept hills green up less in spring, and swamps stay murky. Spruce and birch leaves keep one color all year, since the client fixes it. Where a season's night reaches 0 °C it snows, lays snow and freezes still water; where it rains, snow players didn't place melts.

### Temperature, wetness and insulation

- Temperature is in °C. Your body follows what you feel: the outside temperature (biome, season, time of day, weather, altitude, shelter, water and nearby heat sources) after your clothing and wetness.
- The sidebar shows your body temperature, white from 0 to 30 °C, bluer the colder and redder the hotter. Outside that range you get hungrier and the hunger bar shakes; from −15 °C down and from 41 °C up you move and mine slower, and the heat brings pulses of Darkness. At −20 °C you get vanilla's Freezing effect and its cold damage; at 45 °C heat stroke blinds you and then hurts.
- Every biome has its own temperature, from −30 °C on Frozen Peaks to 30 °C in deserts and savannas (40 °C in summer) and 40 °C in the Nether, except the mild Soul Sand Valley. The End is 0 °C.
- Armor has a climate role: each insulation point keeps 1 °C of cold out, and in the heat it traps warmth. Leather (40 points) is needed in the coldest places and gives heat stroke in the hottest; copper (20), iron (10) and diamond (6) give some warmth; netherite, chainmail and gold (0) are best in the heat. No armor is best everywhere.
- Roofs and caves pull the temperature toward comfortable, and below Y 0 it is always comfortable. Campfires, furnaces, fire and lava warm you, but never past 20 °C; the soul campfire is the strongest.
- Rain, swimming and powder snow make you wet. Wet clothes insulate less, Drenched ones not at all, and being wet chills you. Heat and shelter dry you off: about 20 minutes in the cold, 2 next to a soul campfire.
- Leather no longer cancels Freezing; insulation decides how long a Freezing hit lasts.

### Danger

- There are no mob levels. The area within 5 chunks of world spawn is always safe. From its edge, danger rises evenly with distance: 20% just outside, about 55% at 500 blocks and 100% from 1,000.
- Living somewhere makes it safe, however far out: after 10 hours of play near a chunk, it spawns only plain mobs.
- Leave it, and the danger comes back over 96 hours without players nearby. Only hours the server is running count.
- A block in the Nether counts as 8, as with portals. The End is fully dangerous everywhere. Neither ever fully settles: the Nether stays at 50% or more, the End at 75%.
- Vanilla's regional difficulty follows the same danger. Mobs wearing armor, enchanted mob gear, skeleton horse traps and patrol sizes grow with it, and no longer with the world's age or the time you've lived in a place. The world's difficulty setting and the moon still count.
- The distances and times are set in `danger.json`.

### Mob rarity

- Naturally spawned mobs roll a rarity from the danger where they spawn: Common, Uncommon, Rare, Epic or Legendary. Mobs from spawners, eggs, breeding and commands stay Common.
- Rarity sets how many modifiers a mob has (Uncommon 1–2, Rare 3–4, Epic 5, Legendary 6). Each modifier has a rank from I to X that rises with the danger. The nameplate shows them, for example Fiery X Ethereal III **Zombie**; Common mobs have none. Uncommon and rarer mobs give off particles in their rarity colour.
- Rare and stronger mobs have more health and damage, give more XP and never despawn. A Rare mob has at least 60 health, an Epic one 150 and a Legendary one 600.
- The Ender Dragon (350 health), the Wither (525) and the Warden (875) are always Legendary: they get modifiers by the danger where they appear and drop a rank X book.
- 48 mob modifiers, including Brutal, Rapid, Sharpshooter, Fiery, Frostbitten, Vampiric, Venomous, Withering, Armored, Hardened, Hulking, Regenerating, Shielded, Sunproof, Thorned, Blinking, Hasted, Leaping, Shrouded, Summoner, Volatile, Stunning, Rallying, Grievous, Warding, Enraging, Ethereal, Sundering, Healer, Volley, Bombardier, Stormcaller, Charged (a vanilla charged creeper), and vanilla's Infested, Oozing, Weaving and Wind Charged. On-death modifiers only go off when a player or their pet made the kill.
- Hits can carry fire, frost, poison or wither damage on top of the physical hit, from mobs and from weapons. A weapon's element adds up to 50% at rank X, but mobs of that element are immune: fire does nothing to Husks and blazes, frost and poison nothing to undead, wither nothing to wither skeletons.
- Every damage type has a mob modifier against it, up to 75% at rank X: Hardened for physical hits, and Fireproof, Frostproof, Poisonproof and Witherproof, which also keep burning, freezing, Poison and Wither off the mob at any rank. Fire, Frost, Poison and Wither Protection cut it.
- Pillager patrols follow the danger where they spawn. In settled land they're a few Pillagers; the wilder it is, the bigger they get, and Vindicators, Evokers, Ravagers and Illusioners join in, up to one Ravager (with a rider) and one Evoker or Illusioner. Patrol Evokers drop their Totem 25% of the time.
- In dangerous places a wild rabbit may turn out to be the Killer Bunny.

### Legendary mobs

- Six modifiers, six times the health and at least 600, a boss bar for players within 32 blocks who can see it, and a generated name such as **Gorefang, the Hollow Maw**.
- They spawn only in the most dangerous chunks, at most one per 8×8-chunk region every 3 in-game days.
- A region holds at most 4 living Rare or stronger mobs.
- A Legendary always drops a book with at least one enchantment at rank X. A slime or magma cube that splits leaves Common pieces.

### Enchantments

- Every enchantment goes up to rank X, and an item holds up to 10.
- 73 Primordial enchantments come from the enchanting table, villagers, books and loot. They include Reaching, Swift, Keen, Savage, Executing, Reinforced, Tough, Vital, Hearty, Fleet, Springy, Insulated, Permeable, Waterproof, Vampiric, Venomous, Smelting, Magnetic, Felling, Veining, Harvesting, Parrying, Reflective, Nightsight, Velocity, Nimble, Stunning, and Fire Protection, which replaces vanilla's. `/primordial enchantment <name>` shows what each one does at every rank.
- Every kind of gear can take at least 15 different ones, so no two pieces need to look alike:
  - **Shields** push attackers back, stun them, ready faster, cover a wider angle, let you walk faster while blocking, or strengthen your next hit after a block.
  - **Elytra** make up for slow mining in the air, all of it together with an Aerial tool, and let you fly again sooner after a hit. None protects against damage or makes you fly faster.
  - **Pickaxes** dig tunnels two high, chime when diamonds, emeralds or lapis lazuli are near, and heal you when you mine ores.
  - **Shovels** clear whole columns of gravel or sand, flatten long paths, and dig up archaeology loot.
  - **Hoes** sow whole fields, clear leaves, find food in leaves and grass, give replanted crops a head start, and lead farm animals.
  - **Fishing rods** pull you to walls up to 10 blocks away (6 seconds of cooldown and 5 durability each time), disarm mobs, cook the catch, skip junk, and hold a bite longer. Their hooks can slow, weaken, mark or stun.
- Vanilla enchantments are ranked I to X too, through `primordial:` copies; rank V works about like vanilla's best. Vanilla enchantments found on items turn into their copies.
- Physical Protection replaces vanilla's Protection everywhere. It cuts melee hits only. Each of the seven protections gives 2% per rank on a piece, 80% for a full set at X, and a piece can have only one of them. Insulated and Permeable exclude each other too, and a weapon holds one element: Fire Aspect or Flame, Frostbitten, Venomous or Withering.
- Insulated adds 1 °C of insulation per rank on each piece, so a full set at X is as warm as leather.
- Weaker materials enchant better: gold best, then chainmail, leather, copper and iron, with diamond and netherite last.
- The basics turn up most: Sharpness, Power, Efficiency, Density and Physical Protection. Unique ones such as Reaching, Fleet, Smelting and Magnetic are rare, and Vampiric, Veining, Felling, Stunning and Nightsight rarer still. The odds are the same in the enchanting table, chests and book drops.
- Marking, on bows, crossbows and tridents, marks one target at a time for 10 seconds: it glows and takes 3% more damage per rank from everything. Hitting another target moves the mark. Waterproof keeps you drier and dries you faster.
- An item's name colour shows its rarity, from the sum of its enchantment ranks: Uncommon from 1, Rare from 10, Epic from 20, Legendary from 35. Books follow the same rule.
- Item lore shows what each Primordial enchantment does that the tooltip doesn't. `/primordial inspect` lists the held item's enchantments with their values.

### Loot

- Rare mobs drop an enchanted book 10% of the time, Epic mobs 35%, Legendary mobs always. The book drops on the ground like any other drop. A player or their wolf must have hurt the mob.
- Mobs drop gear only the vanilla way, from what they wear. Vanilla drops are untouched, so gunpowder, bone and iron farms keep working.
- Chests in generated structures can hold enchanted gear and books, better in more dangerous structures: best in ancient cities, end cities and bastions, plainest in villages. The danger of the area doesn't matter.

### Area fatigue

- Every kill lowers mob XP, Rare-and-stronger spawn chances and book drops by 10% within 32 blocks of where the mob spawned, for an hour. Ten kills in one spot bring them to zero.
- XP farms and Rare-mob farms stop paying, but farms still work for regular mob drops.

### Villager trades

- Villagers and wandering traders sell enchantments up to rank III, or lower where vanilla's top rank is lower. Higher ranks come from strong mobs, the enchanting table, chests and the anvil.

### Villager quests

- Every villager with a profession sells a Quest Book for 4 emeralds. It rolls a task from that profession when you carry it: a fletcher wants skeletons shot down, a cleric wants zombies splashed with Healing, a cartographer wants a biome mapped, a fisherman wants tropical fish. 123 tasks across the 13 professions, plus a few rare special ones (the Warden, the Wither, a Legendary mob), all things to do rather than items to hand in.
- Right-click to read it: one page has the villager's favor in their own words, the task, your progress and the reward. Some quests have two objectives, such as slaying both zombies and skeletons. The lore tracks progress too.
- A done book rings a bell and glows. Right-click a villager of the same profession with it to turn it in, with a cheer and a fanfare, for XP and emeralds; a chat message says what you got.
- Harder tasks pay more, up to 8 times as much. Anything you could finish from a full chest (planting saplings, crafting arrows, composting) pays least; raids, ores, elder guardians and bosses pay most. Quests are the way to earn XP now that mob farms stop paying.
- Tasks get bigger and harder as your XP level rises, and each rolls Common, Uncommon, Rare or Epic for bigger counts and rewards.
- At most three books at once; picking a fourth closes the trades and tells you why. A book is gone when it leaves your inventory: dropped, put in a chest or any other slot, or when you die.

### Food

- Effort feeds more. Self-farming food (cooked chicken, golden carrots, melons, honey, baked potatoes) restores less; stews, pumpkin pie and cake restore more and add a few seconds of Regeneration. Rabbit stew is the best food.

### Wolves

- Wolf armor takes enchantments that work on the wolf: Vital, Reinforced, Tough, Steadfast, Resilient, Fleet, Savage, Executing, Crippling, Weakening, Vampiric, the four element protections, and vanilla's Blast Protection, Thorns, Unbreaking, Mending and both curses.

### Broken items

- Items never break. At 0 durability they become **Broken**: they do nothing until repaired, right-clicks included, and the grindstone refuses them.

### Ironman

- `/primordial ironman` (at level 1 or below, then `/primordial ironman confirm` within 30 seconds) halves your max health. When you die, all your items are destroyed and all your XP is lost, and the server hears how long you lasted once it's over an hour. Your name shows dark red. Only an operator can turn it off.

### Ores and Diamond Nuggets

- Furnaces turn ores and raw iron, gold and copper into one nugget instead of an ingot.
- Diamonds from ores and loot drop as Diamond Nuggets; nine craft into a diamond, and a diamond crafts back into nine.
- Iron golems drop nuggets, smiths buy nuggets, iron gear costs three times the emeralds and enchanted diamond gear also costs diamonds (fewer than crafting it).
- The netherite upgrade takes a netherite block instead of an ingot.

### Quality of life

These can be turned off in `world.json` or `player.json`:

- Right-click a ripe crop with a hoe to harvest and replant it.
- Day and night length in real minutes: a 20-minute day and a 10-minute night by default (vanilla has 10 each). Operators can change them in game with `/primordial time daylength` and `nightlength`.
- Anvil repairs cost no levels and add no prior-work penalty.
- The anvil never says "Too expensive!": costs stop at 39 levels.
- Double doors open together.
- Leaves decay instantly once no log holds them.
- Leaf litter is less common.
- Endermen don't pick up blocks, and sweet berry bushes don't hurt players.
- Sleeping doesn't clear the weather.
- Phantoms spawn in the night sky instead of from not sleeping.
- The Ender Dragon always drops an elytra.
- Elytra are for building, not travel: double-jump to fly like creative mode, slower than walking, and sprinting doesn't speed it up. Rockets, bows, crossbows and tridents don't work in flight, and taking damage or attacking grounds you for 3 seconds, less with Buoyant. Creative mode flies as in vanilla.
- Dirt paths make you move 10% faster.

### Recipes and drops

- Primordial's recipes show up in the recipe book once you have an ingredient, and the furnace's book shows the nuggets you get.
- Crafting stairs gives 6 instead of 4.
- The stonecutter cuts every wood type: logs into planks, planks into stairs, slabs and fences, one for one.
- Logs craft into 4 wood instead of 3.
- Any stained glass, glass pane, terracotta, candle or concrete powder can be dyed another colour, one block at a time.
- Wool crafts into 4 string.
- Packed Ice crafts into 9 Ice, and Blue Ice into 9 Packed Ice.
- A Block of Quartz crafts back into 4 Nether Quartz.
- Chainmail armor is crafted from iron nuggets.
- Rotten flesh smelts into leather.
- Shears, flint and steel, shields and crossbows smelt into an iron nugget and brushes into a copper nugget, Broken or not, like vanilla's metal tools and armor.
- Ender chests drop as themselves with any tool, no Silk Touch needed.
- Jungle leaves drop saplings twice as often.
- Rotten flesh, raw and cooked meat and fish, eggs and poisonous potatoes can be composted.

### Advancements

- 38 advancements in three new tabs (Survival, Frontier, Treasure), shown in the normal advancements screen. They teach each system as you meet it.

### Sidebar

- The scoreboard sidebar's title is coloured by the danger where you stand, from green (safe) to red (wild), and the first line gives it as a percentage. Below it are your body temperature, your insulation, your wetness and, in the Overworld, the season and day. Each player sees only their own values.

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
| `danger.json` | How danger rises with distance from spawn, how fast chunks settle and turn wild again, the safe spawn area, Nether and End danger, Rare and stronger mob health and damage, Legendary rules |
| `rarity.json` | Rarity chances for mobs, item rarity by rank sum, XP multipliers |
| `mob_modifiers.json` | Each mob modifier's values, weight, lowest danger and the mobs it rolls on. Values go from `min` at rank I to `max` at rank X |
| `item_modifiers.json` | Each Primordial enchantment's values, weight and the items it rolls on. Values go from `min` at rank I to `max` at the top rank |
| `vanilla_enchants.json` | The ranked copies of vanilla enchantments: values at rank I and X, weight, on or off, and the items each goes on |
| `enchanting.json` | Top enchantment rank, enchantments per item, highest rank villagers sell |
| `loot.json` | Book drops, chest loot, area fatigue, ore nuggets |
| `chest_danger.json` | How dangerous each structure is, which decides its chests' loot |
| `combat.json` | Elements, resistances, stuns, Thorned and Vampiric caps |
| `temperature.json`, `insulation.json`, `biomes.json`, `heat_sources.json` | Temperature, body states, wetness, Freezing, heat stroke, insulation points per item, temperature per biome, warmth and reach per heat source |
| `armor.json` | Armor, toughness and durability per armor piece |
| `enchantability.json` | How good each item's enchanting table results are |
| `seasons.json` | Season length and seasonal effects |
| `player.json` | Ironman health, elytra flight, path speed |
| `hud.json` | Whether the sidebar shows by default |
| `world.json` | Harvesting, doors, leaves, griefing, phantoms, dragon elytra, day and night length, anvil rules, the Killer Bunny |
| `patrols.json`, `patrol_members.json` | Patrol caps, the Evoker's Totem chance, and which illagers join patrols |
| `quests.json`, `quest_pool.json` | Quest Book price and limit, rarity, rewards, and the tasks each profession gives |
| `food.json` | Hunger, saturation and Regeneration per food |

A file only needs the values you change; everything else uses the defaults, so updates bring in new defaults without touching your choices:

```json
{ "settle_hours": 20 }
```

Each file links to a JSON Schema in `config/primordial/schema/`, so editors such as VS Code show descriptions, ranges and autocomplete. A bad value logs a warning naming the file and key, and the default is used instead.

- `/primordial reload` applies changes without a restart. Its reply names the changes that need one: `enchanting.max_rank`, each item modifier's `weight`, `ranks` and `rolls_on`, and each vanilla enchantment copy's `weight`, `min` and `max`.
- `/primordial config` shows every value you've changed.

### Config editor

Open [`tools/config-editor/index.html`](tools/config-editor/index.html) in a browser. It works offline. Change values and **Export zip**; unzip it into `config/primordial/`. **Load folder** (or drag the folder onto the page) opens an existing config. Changed values are highlighted, with the default and a reset button next to them. Every file has a tab except `quest_pool.json`, which is edited by hand.

## Commands

| Command | Who | Does |
|---|---|---|
| `/primordial hud` | Everyone | Show or hide the sidebar |
| `/primordial enchantment <name>` | Everyone | What a Primordial enchantment does, and its value at each rank |
| `/primordial inspect` | Everyone | The held item's enchantments, or the looked-at mob's rarity, danger and modifiers |
| `/primordial ironman` | Everyone | Explains Ironman |
| `/primordial ironman confirm` | Everyone | Become an Ironman |
| `/primordial ironman off <player>` | Operators | Turn Ironman off for a player |
| `/primordial give <players> diamond_nugget [count]` | Operators | Give Diamond Nuggets, which `/give` can't make |
| `/primordial reload` | Operators | Reload config |
| `/primordial config` | Operators | Show changed values |
| `/primordial time daylength [minutes]` | Operators | Show or set how long a day lasts, saved to `world.json` |
| `/primordial time nightlength [minutes]` | Operators | The same for the night |
| `/primordial time rate [multiplier]` | Operators | Show or set how fast in-game time runs, for testing seasons |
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
- Balance values live in `modifiers.xlsx`. `python tools/export_defaults.py` exports them to the built-in config in `src/main/resources/data/primordial/defaults/`; then `./gradlew build` (the game tests write the schemas) and `python tools/config-editor/bundle.py` so the editor's schemas match.
- `python tools/generate_enchantments.py` writes an enchantment for each item modifier; run it after adding or renaming one.
- `python tools/generate_advancements.py` and `python tools/generate_season_biomes.py` write the advancement (recipe book unlocks included) and seasonal biome data files.
- [`coredoc.md`](coredoc.md) is the full design document.
