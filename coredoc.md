# Primordial: Core Design Document

Primordial is a server-side Fabric mod that adds seasons, a survival temperature system, regional mob levels, RPG-style rarity, and a loot and crafting economy. Everything runs on the server and works with unmodded vanilla clients.

## Contents

1. [Design principles](#1-design-principles)
2. [Rarity](#2-rarity)
3. [Item modifiers](#3-item-modifiers)
4. [Mob modifiers](#4-mob-modifiers)
5. [Mob levels](#5-mob-levels)
6. [Player health and level](#6-player-health-and-level)
7. [Loot, shards and scrapping](#7-loot-shards-and-scrapping)
8. [Temperature, insulation and wetness](#8-temperature-insulation-and-wetness)
9. [Freezing](#9-freezing)
10. [Heat stroke](#10-heat-stroke)
11. [Temperature damage](#11-temperature-damage)
12. [Player HUD](#12-player-hud)
13. [Seasons](#13-seasons)
14. [Pacing and consequences](#14-pacing-and-consequences)
15. [Reasons to come back](#15-reasons-to-come-back)
16. [Difficulty presets](#16-difficulty-presets)
17. [Configuration](#17-configuration)
18. [World permanence](#18-world-permanence)
19. [Advancements](#19-advancements)
20. [Optional extras](#20-optional-extras)
21. [Open questions](#21-open-questions)

The modifier list, insulation values and level tables live in [`modifiers.xlsx`](modifiers.xlsx).

---

## 1. Design principles

- Common, Uncommon, Rare and Epic are shared rarity tiers for items and mobs.
- Rarity decides how many modifiers something has, not how strong each one is.
- The world is divided into leveling zones: every biome patch has a level range based on its distance from the world origin, and every mob that can damage a player spawns within it.
- Mob level raises base health, attack damage and the chance of modifiers. It is generated at spawn and persists.
- Players start with vanilla health and gain health with their XP level.
- Modified items come from rare mob drops and chest loot, and can be improved with shards.
- Equipment provides whole-number insulation points, which combine into an insulation percentage. There are no separate cold or heat resistance values or modifiers.
- Wetness reduces insulation, and can push it negative.
- Armor is not automatically the best survival clothing. Equipment trades combat strength against environmental protection.
- Every value, threshold and probability is configurable.
- All systems are server-authoritative and compatible with vanilla clients.
- Primordial permanently changes the world it runs in (section 18). Removing it is not supported.
- Every value has one default and can be overridden per server (section 17).

### Design direction

Primordial is a slower, more deliberate way to play Minecraft. Seasons and temperature make the world feel alive and give everyday play stakes. Levels, modifiers and shards give experienced players new goals in a game they already know.

**Pillars**

1. **Time matters.** The year turns, and winter is coming. Players plan ahead: food, fuel, clothing, shelter.
2. **Distance is the difficulty dial.** Players choose their risk by choosing where to go. Home near spawn is safe; the frontier pays better and can kill you.
3. **Preparation beats grinding.** Most dangers can be avoided by packing the right gear, food and timing, not by having higher numbers.
4. **Consequences, not punishment.** Mistakes cost something real (items, time, a wasted expedition), but never wipe out hours of progress.
5. **Every item tells a story.** A modified item records where it came from and what it took to improve it, so loot is worth looking at.
6. **Readable on a vanilla client.** Everything a player needs to decide is visible through names, lore, the scoreboard or the world itself.

**Guardrails: slow, never tedious**

- Every slowdown must create a decision, not a wait. Winter asks "did you prepare?", not "wait 2 hours".
- No per-item timers or inventory chores, such as food spoilage on every stack.
- Systems explain themselves in game. A player should never need a wiki to survive their first winter.
- Nothing forces a playstyle. Builders near spawn can avoid the frontier and still enjoy seasons.

---

## 2. Rarity

Items and mobs share four rarity tiers. They reuse Minecraft's own rarity names and colors.

| Rarity   | Color (vanilla) | Mob modifiers | Item enchantments | Meaning                                         |
|----------|-----------------|--------------:|------------------:|-------------------------------------------------|
| Common   | White           | 0             | 0                 | No modifiers                                    |
| Uncommon | Yellow          | 1–2           | 1–3               | Basic modified equipment or enemies             |
| Rare     | Aqua            | 3–4           | 4–6               | Strong combinations of modifiers                |
| Epic     | Light purple    | exactly 5     | 7 or more         | Highly modified equipment or dangerous enemies  |

A mob's rarity is rolled with its modifiers, and five is its maximum; an element only counts when it fills a modifier slot. An item's rarity follows how many enchantments it carries (vanilla and Primordial alike, curses excluded), so enchanting or a shard can raise it.

---

## 3. Item modifiers

Items can generate with random modifiers according to their rarity. Each modifier is only allowed on the item types it makes sense for: for example, movement speed only rolls on boots.

Modifier categories:

- **Combat:** attack damage, attack speed, knockback, reach.
- **Defense:** maximum health, armor, armor toughness, knockback resistance.
- **Movement:** movement speed, jump strength, safe fall distance, step height.
- **Environmental:** insulation points, wetness resistance, drying speed.
- **Utility:** mining speed, durability, luck, breathing.
- **Special abilities:** on-hit effects such as lifesteal, Freezing or setting the target on fire.

Where a vanilla attribute exists (for example `movement_speed` or `armor`), the modifier is an attribute modifier on the item, so vanilla clients show it in the tooltip. Custom effects need server-side logic and are described in the item's lore.

---

## 4. Mob modifiers

Mobs can spawn with random modifiers according to their rarity. Modifiers are picked from configurable pools, and each modifier is only allowed on mobs it makes sense for (a ranged-only modifier never rolls on a zombie, and Sunproof only rolls on undead that burn in daylight).

### Nameplates

A modified mob shows its level, name and modifiers on one line, using the mob's normal custom name:

> **Level 40 Zombie** (Hasted, Regenerating, Vampiric)

- "Level 40 Zombie" uses the mob's rarity color; the modifier list is gray.
- The modifier names shown must match the modifiers actually applied.
- A vanilla nameplate can only show one line. A second line would need an extra text-display entity riding every mob, so it is not used.
- Bosses (Wither, Ender Dragon) show the same text in their boss bar.

---

## 5. Mob levels

### Which mobs

Every mob that can deal damage to a player gets a level: hostile mobs, neutral mobs (Enderman, Zombified Piglin, Wolf, Iron Golem, Bee, Polar Bear, Goat, Llama, Dolphin, Panda, Pufferfish) and bosses.

- **Harmless neutral mobs** (Bee, Llama, Dolphin, Panda, Pufferfish) get level-scaled health but no modifiers.
- **Wolves and iron golems** roll a level in their zone's range when they spawn or are built, like any other mob.
- **Tamed mobs** level up separately by earning XP; see [Tamed mobs](#tamed-mobs).

### Level curve

Level is based on horizontal distance from the world origin. The curve below gives the level at any point; zones (next section) turn it into a level range per area.

```
distance = sqrt(x² + z²)
level    = clamp(base + (80 − base) × distance / max distance, base, 80)
```

| Dimension | Level at origin | Reaches level 80 at | Blocks per level |
|---|---:|---:|---:|
| Overworld | 1 | 20,000 blocks | about 253 |
| Nether | 40 | 2,500 blocks (20,000 ÷ 8, matching Nether travel) | about 63 |
| End | 70 | 10,000 blocks | 1,000 |

The Ender Dragon, on the End's central island, is level 70. Zones are areas on the map, so height doesn't change a zone's range, except for the small depth bonus below.

### Leveling zones

Biomes work like leveling zones in an MMO. Each patch of biome is a **zone** with a name and a **level range**, such as *Dark Forest, level 24–29*, and mobs there spawn within that range. Players always know how dangerous an area is before they fight in it.

**What a zone is.** Biomes are not neat regions, so zones are found like this:

1. The map is sampled on a 16-block grid (one sample per chunk) from the world generator's biome map, at surface height. This works for chunks that haven't been generated yet, and is the same on every server with the same seed.
2. Neighbouring samples with the same biome are joined into one patch (flood fill), up to 2,048 chunks.
3. **Edge biomes** (rivers, beaches, stony shores) and patches smaller than 16 chunks don't become zones of their own. They join the largest neighbouring zone, so crossing a river doesn't flash a new banner.

**Level range.** A zone's range runs from the curve's level at its nearest point to the origin to the level at its farthest point:

- At least **6 levels** wide. Smaller zones are widened around their middle.
- At most **15 levels** wide. Bigger zones (oceans, huge deserts) are split into distance bands of up to 15 levels. Each band is its own zone with the same name.
- Spawning mobs roll their level evenly within the range, then keep it (next section).

**Caching.** Zones are worked out on a background thread when a player first comes near, and saved in the world's `data/primordial/zones` folder: one small table of zones (id, biome, range) plus a chunk-to-zone index. Each file is written through a temporary file and records the zone settings it was built with; a file that can't be read, or that was built with other settings, is rebuilt. Since zones come from the seed, the cache can be deleted, or rebuilt with `/primordial zone rebuild`, with the same result.

**Seasons.** Zones are always built from the world generator's base biomes, never from the biome currently stored in the chunk. Seasonal swaps (`forest` → `forest_winter`) don't change zones, ranges or names.

**Underground.** Cave biomes (Lush Caves, Dripstone Caves, Deep Dark) use the level range of the surface zone above them. Their banner shows the cave biome's own name.

**Depth bonus.** Below Y 0 (the deepslate layer), mobs spawn slightly higher: **+1 level per 16 blocks below Y 0, up to +4** at the bottom of the world. The whole range shifts, so a level 24–29 zone becomes 28–33 at Y −64, and the banner and scoreboard show the shifted range when you go that deep. The bonus is configurable and can be turned off.

**Nether and End.** Nether and End biomes are split into zones the same way, using their own curves (Nether 40–80, End 70–80).

### Zone banner

Entering a new zone shows a vanilla **title and subtitle**, like a zone announcement in an MMO:

> **Dark Forest**
> Level 24–29 · Winter

- The level range is colored by how dangerous its top level is for you (see XP by level difference, section 14): gray, green, yellow, orange or red. A zone whose lowest level is a fair fight is never red. A new player's level 0 counts as 1.
- In the Overworld the subtitle ends with the season.
- The banner appears after you've been in the new zone for 3 seconds, and the same zone won't announce itself again within 5 minutes. Walking along a border doesn't spam titles.
- The first time a player enters a zone, the title is gold and reads *Discovered: Dark Forest*.
- The scoreboard gets a **Zone** line with the current zone's name and range.
- Servers can switch the banner to the action bar, or turn it off, in `hud.json`.

### Level decided at spawn

Level is rolled once, within the zone's range at the mob's spawn position, and stored on the mob. This means:

- Mobs keep their level when players move away.
- Luring a mob into a more dangerous region does not make it stronger.
- Existing mobs keep their generated stats, and levels survive server restarts.
- Several nearby players never cause a mob's level to change.

### Tamed mobs

- A mob keeps its current level when it is tamed.
- From then on it earns XP whenever it kills a mob or helps the player kill one, and levels up like a player, up to 80. Leveling raises its health and damage using the mob scaling below.
- Both the pet and the player get the killed mob's full XP; neither takes it from the other. "Helped" means the pet hit the mob within the last 10 seconds before it died.
- The pet's level is shown in its name, for example **Level 12 Wolf**.

### Health and damage scaling

Level scaling multiplies the mob's vanilla base health and attack damage **before** modifiers are applied. **A level 1 mob has exactly vanilla stats**; scaling starts from level 2. Scaling compounds, with separate rates for health and damage:

```
health multiplier = 1.034 ^ (level − 1)     → ×14.0 at level 80
damage multiplier = 1.014 ^ (level − 1)     → ×3.0 at level 80
```

A level 80 zombie has about 280 HP and hits for about 9 HP. Weapons grow at the same 3.4% per item level as mob health, so a level-matched weapon keeps kill times steady. Damage grows more slowly than health so that fights get longer rather than just deadlier, because players only reach 40 HP (section 6). Harmless neutral mobs use only the health multiplier.

Alternatives considered (all can be compared in the Levels sheet):

| Method | Formula | At level 80 | Feel |
|---|---|---|---|
| Linear % | `1 + r × (L − 1)` | health ×4.2 at r = 4% | Predictable; later levels matter less |
| Flat per level | `base + n × (L − 1)` | zombie +79 HP at n = 1 | Weak mobs grow relatively more than strong ones |
| **Compounding (chosen)** | `(1 + r)^(L − 1)` | health ×14.0 at r = 3.4% | Each level matters as much as the last; keeps pace with weapon scaling |
| Tiers | step every 10 levels | 8 steps | Easy to read ("tier 5 zone"), with jumps at borders |

### Rarity chance by level

- Low-level mobs are mostly Common.
- Higher-level mobs are increasingly Uncommon.
- Rare mobs become more common in dangerous regions.
- Epic mobs are exceptionally dangerous encounters.

The rarity probabilities are configurable. Rarer mobs are worth more: kill XP and drop chances are ×1.5 for Uncommon, ×3 for Rare and ×6 for Epic mobs (`rarity.reward_mult_*`).

---

## 6. Player health and level

Players start at vanilla's **20 HP (10 hearts)** and grow to **40 HP (20 hearts)** at player level 80.

```
max health = 20 + 20 × (player level − 1) / 79, rounded to whole hearts
```

That is one extra heart about every 8 levels. Vital items (+max health) stack on top.

### Player level is the vanilla XP level

Player level is the normal XP level on the XP bar, capped at 80. Because health now depends on it, vanilla XP changes:

- **XP curve.** Vanilla up to level 30, then a flatter curve, and mob XP scales with mob level (section 14).
- **Enchanting and anvils never spend levels**, because spending levels would cost health. They require a minimum level and cost materials instead (section 14).
- **Death** keeps your level but loses progress inside it (section 14).

---

## 7. Loot, shards and scrapping

### Where modified items come from

- **Chest loot.** Uncommon to Epic items, with rarity scaling with the chest's distance from the origin, using the same level curve as mobs.
- **Mob drops (very rare).** Higher-level mobs drop higher-rarity items more often.
- Crafted, fished and traded items are always Common.

**Item level.** A modified item stores the level of the mob or chest region it came from, shown in its lore ("Item level 42"). It is used for scrapping chances below.

### Shards

Three custom shards improve modified items, like currency orbs in action RPGs. They look like vanilla shards but are separate items: vanilla Prismarine, Amethyst and Echo Shards do nothing, so farming the real items does not help.

| Shard (custom name) | Looks like | Used on | Effect |
|---|---|---|---|
| Shard of Tides | Prismarine Shard | Uncommon | Adds one modifier |
| Shard of Resonance | Amethyst Shard | Rare | Adds one modifier |
| Shard of Echoes | Echo Shard | Epic | Rerolls one random modifier |

- Each shard has a custom name, rarity color and lore explaining what it does. Technically it is a plain item with the shard's `item_model` and a Primordial tag, which vanilla clients display correctly.
- **Rarity upgrades.** Adding a modifier can push an item past its tier. Shard of Tides on an Uncommon with 2 modifiers makes it Rare (3). Shard of Resonance on a Rare with 4 makes it Epic (5).
- Epic items already have the maximum of 5 modifiers, so Shard of Echoes replaces one random modifier with a new compatible one instead.

### Applying shards

1. **Smithing table (first choice).** Shard in the addition slot, item in the base slot. The vanilla smithing table's template slot only accepts items the server registers as templates, so this needs testing with a vanilla client.
2. **Fallback, if the smithing table is too difficult:** combine the shard and the item in a crafting table or the inventory crafting grid. The server shows the result in the output slot, which works on vanilla clients.

### Shard drops

- **Shard tier follows the killed mob's level** (default bands, configurable): Shard of Tides from level 10, Resonance from level 30, Echoes from level 60. Higher-level mobs within a band drop more often. Past a band, mobs still drop the lower shards, each rolled on its own at half its base chance (`loot.lower_shard_chance_mult`).
- **Every helper rolls.** Each player who hit the mob within the last 10 seconds, and dealt their share of the damage, rolls their own drops and gets their own kill XP. Only they can pick up what they got.
- **Epic kills** always give each helper a modified item. An Epic mob spawning warns players within 48 blocks, and its death is announced in chat (`rarity.epic_spawn_warning`, `rarity.epic_kill_announcement`).
- **Player kills only.** The player must have dealt most of the damage. Mobs from spawners and mobs killed by fall damage, lava or other mobs never drop shards.
- **Area fatigue** (below) lowers shard drops in areas where many mobs were killed recently.
- No daily cap. Chest loot is never limited: exploration is the intended main source.

### Area fatigue

Player-kill rules alone don't stop XP farms: players can still build farms around natural spawns without spawners. Area fatigue covers:

- **Modified item drops** and **shard drops**.
- **All XP from killing mobs**, for players and pets. There is only one XP system, the vanilla XP bar, so this is all kill XP. XP from ores, smelting, breeding and fishing is not affected.

How it works:

- The server counts mob deaths in each small area (default: a 32-block radius) over a rolling window (default: 60 minutes). This count is shared by all players, so splitting a farm between friends doesn't help. A kill counts where the mob spawned, so luring mobs elsewhere doesn't help either, and the count is saved with the world, so a restart forgives nothing. Only hostile kills a player took part in count; raids don't.
- The first time fatigue lowers a player's XP in a session, the action bar says "This area is overhunted".
- Each recent kill in the area lowers drop chances and kill XP by a set amount (default 5%), down to zero.
- Fatigue fades as the window rolls on, so an area recovers after an hour without kills.
- Players who roam, explore and fight in different places never notice it.


### Scrapping

Unwanted modified items are scrapped in a **grindstone**, which already strips enchantments in vanilla. Only looted items (mob drops and chest loot) scrap into shard fragments; crafted and traded gear grinds like vanilla (`loot.scrap_looted_only`). Scrapping gives no XP. The item is destroyed and gives:

- **Fragments** of the item's tier: Uncommon gives Tides fragments, Rare gives Resonance fragments, Epic gives Echoes fragments. Nine fragments combine into one shard in a crafting grid.
- **A chance at a whole shard** of the same tier. The chance grows with item level, rarity and number of modifiers:

```
whole shard chance = rarity base + per modifier × modifiers + per level × item level
```

Default values are in the Shards sheet. For example, a level 60 Epic item has about a 21% chance, and a level 10 Uncommon item with 1 modifier about 3%.

---

## 8. Temperature, insulation and wetness

Insulation and wetness are part of one temperature simulation. The temperature system decides the environmental temperature; insulation and wetness decide how quickly the player's body temperature follows it.

### Temperature model

Temperature uses one scale for both the environment and the player's body: **−100 (lethal cold) to +100 (lethal heat), with 0 comfortable**.

**Environment temperature** is the sum of:

| Factor | Effect |
|---|---|
| Biome | From the vanilla biome temperature: snowy biomes about −40, plains 0, desert and badlands +35, Nether +45 |
| Season | Winter −25, autumn and spring −5, summer +15 (section 13) |
| Time of day | Night −10 on the surface; deserts −25 at night |
| Weather | Rain −10, snow −15, thunderstorm −15 |
| Altitude | −1 per 8 blocks above Y 100 |
| Underground | Below Y 40 with no sky, temperature moves halfway toward 0. Caves are shelter from both cold and heat |
| Heat sources | Campfire, fire, furnace, lava or magma within 5 blocks: up to +30, stronger the closer you are |
| Water | Standing in water −40, and wetness rises |

**Body temperature** moves toward the environment every second:

```
change = (environment − body) × base rate × (1 − effective insulation)
```

In heat, insulation works against you: when the environment is above 0, insulation also adds `+40 × insulation %` to the environment. Heavy winter clothing in a desert causes heat stroke. Players have to change clothes for the climate, which is the main reason insulation and armor are separate.

| Body temperature | State | Effect |
|---:|---|---|
| −100 to −70 | Freezing | Freezing effect; cold damage |
| −70 to −40 | Cold | Slower movement and mining |
| −40 to −15 | Chilly | Hunger drains faster |
| −15 to 15 | Comfortable | None |
| 15 to 40 | Warm | Thirstier: hunger drains faster |
| 40 to 70 | Hot | Slower attack speed; Temperature text turns gold |
| 70 to 100 | Heat stroke | Blindness, then heat stroke damage (section 10); text turns red |

Entering Freezing, Hot or Heat stroke also flashes the state on the action bar.

### Insulation points

Each wearable piece gives a whole number of **insulation points**. The player's points are added up and turned into an insulation percentage:

```
insulation % = 100 × points / (points + K)        (default K = 10)
```

This has diminishing returns: more gear always helps, but 100% is never reached. Defaults (editable in the Insulation sheet):

| Set | Head / Chest / Legs / Feet | Points | Insulation |
|---|---|---:|---:|
| Leather | 3 / 5 / 4 / 2 | 14 | 58% (Medium) |
| Copper | 1 / 2 / 2 / 1 | 6 | 38% (Low) |
| Chainmail | 0 / 1 / 1 / 0 | 2 | 17% (Worst) |
| Iron | 1 / 2 / 1 / 1 | 5 | 33% (Low) |
| Gold | 1 / 1 / 1 / 1 | 4 | 29% (Low) |
| Diamond | 1 / 2 / 2 / 1 | 6 | 38% (Low) |
| Netherite | 2 / 3 / 2 / 1 | 8 | 44% (Medium) |

Turtle Shell gives 2 and Elytra gives 1. The Insulated modifier adds +1 to +7 points per piece, and item level decides the roll, so only high-level loot reaches +7. Leather with four +7 pieces gives 42 points (81%), the only way to reach Best.

| Insulation | Quality |
|-----------:|---------|
| 0–20%      | Worst   |
| 20–40%     | Low     |
| 40–60%     | Medium  |
| 60–80%     | High    |
| 80–100%    | Best    |

### Wetness

Wetness is a separate player value for accumulated moisture. It increases from rain, swimming, contact with water, powder snow and other configurable conditions.

Wetness multiplies insulation:

| Wetness  | State    | Insulation multiplier |
|---------:|----------|----------------------:|
| 0–5%     | Dry      | 100%                  |
| 5–25%    | Damp     | 80%                   |
| 25–50%   | Wet      | 50%                   |
| 50–80%   | Soaked   | 10%                   |
| 80–100%  | Drenched | −15%                  |

```
effective insulation = insulation % × wetness multiplier
```

Example: a player with 80% insulation who is Wet has `80% × 0.50 = 40%` effective insulation. A Drenched player has negative insulation, so they lose heat faster than an unprotected player.

### Drying

Wetness decreases through natural drying over time, standing near heat sources, shelter, dry weather and other configurable effects. Drying speed depends on the surrounding conditions.

### How it plays out

- High insulation protects against cold.
- Low insulation gives limited protection.
- Wet equipment becomes less effective, and Drenched equipment speeds up heat loss.
- Heat sources help players recover from cold.
- Specialized equipment makes otherwise deadly regions survivable.

---

## 9. Freezing

Primordial uses the vanilla **Freezing** status effect (`minecraft:freezing`, added in 26.4; see the [wiki](https://minecraft.wiki/w/Freezing)). In vanilla it works as if the entity were in powder snow: movement slows to half over 140 ticks (7 seconds), then it takes 1.5 HP of freeze damage every 40 ticks (2 seconds). Being on fire counters it, and undead mobs are immune. Blazes, magma cubes and striders take extra damage from it.

- **Insulation decides Freezing, not leather.** Primordial removes the vanilla rule that any leather armor piece cancels the effect. Instead, effective insulation (after wetness) reduces how long Freezing lasts and how quickly it builds, by a configurable amount. Leather still matters through its insulation points.
- The **Freezing** mob modifier makes a mob's attacks apply the Freezing effect, with configurable chance, duration and cooldown.
- A Freezing hit also immediately lowers the victim's body temperature, so the attack actually chills the player rather than only applying a debuff.
- Low environmental temperature can build up freezing exposure on its own and eventually apply the Freezing effect.
- While Freezing is active, cold exposure is worse: slower movement, impaired actions where appropriate, and higher risk of cold damage.
- Having the Freezing effect does not mean the player is at the most dangerous temperature.

### Avoiding a feedback loop

1. A Freezing attack causes an immediate temperature drop and applies the Freezing effect.
2. While the effect is active, it increases ongoing heat loss or slows recovery.
3. The temperature system alone decides whether the player reaches damaging cold thresholds.

---

## 10. Heat stroke

Heat stroke is the hot-side mirror of Freezing, with the same timing.

1. Hot climates, weather, nearby heat sources and high insulation raise body temperature.
2. When body temperature passes the heat stroke threshold, the player gets **Blindness** and heat stroke starts building.
3. After **140 ticks (7 seconds)** at or above the threshold, the player also takes damage every **40 ticks (2 seconds)** for as long as they stay above it, while Blindness continues.
4. Damage starts at **1.5 HP** per hit and grows with how far body temperature is above the threshold.
5. Heat stroke damage can never be higher than fire damage: at most **2 HP per 40 ticks** (1 HP per second).
6. While the player is on fire or in lava, heat stroke damage stops completely (section 11), but Blindness and the rising temperature continue.
7. The only warning is the Temperature line on the scoreboard turning red as the player nears the threshold (section 12).

---

## 11. Temperature damage

One controller handles all temperature damage, so two systems never punish the same exposure.

- If the player is burning or in lava, vanilla fire and lava damage take priority, and heat stroke damage is suppressed.
- Temperature still rises normally while burning, and heat-related effects still apply.
- Once the player stops burning or leaves lava, heat stroke damage resumes if they are still above the threshold.
- The same rule applies to cold: while the player is taking vanilla freeze damage (the Freezing effect or powder snow), cold tick damage is suppressed.

---

## 12. Player HUD

Temperature, wetness, insulation and level are shown on the **scoreboard sidebar**, for example:

```
 Primordial
 Temperature   Hot
 Wetness       Damp 18%
 Insulation    46%
 Level         23
 Zone          Dark Forest 24–29
```

- A Season line shows the season and day, for example "Winter, day 3/24".
- The Temperature text changes color with danger: **gold** when Hot, **red** in heat stroke, and **aqua** when Cold or Freezing.
- The vanilla sidebar shows one objective to everyone, listing every player's score, so each player would see everyone's values. To show each player only their own, the server sends each player their own sidebar through scoreboard packets. Vanilla clients support named lines with custom colored text on the right, so states like "Hot" can be shown instead of raw numbers.
- The sidebar can only show one objective at a time, so this takes it over from vanilla `/scoreboard` and other server-side mods. A per-player command hides or shows it.

---

## 13. Seasons

Seasons are the main source of immersion and long-term planning.

### The year

- Four seasons of at least 20 in-game days each. Default: **24 days**, three full moon cycles, so a season always changes on the same moon phase. A year is 96 days, at most 32 hours of play, and less in practice because players sleep through most nights. Season length is configurable, with a minimum of 20.
- A 24-day winter is about 8 hours of play without outdoor crops, so greenhouses and food storage are essential, not optional.
- The season is shared by the whole server and shown on the scoreboard.

### What changes

| | Spring | Summer | Autumn | Winter |
|---|---|---|---|---|
| Temperature | −5 | +15 | −5 | −25 |
| Crops outdoors | Fast | Normal | Normal, harvest bonus | Do not grow |
| Animals | Breed, more babies | Breed | Breed | Do not breed |
| Weather | Frequent rain | Dry, thunderstorms | Rain | Snow in cold biomes |
| Mobs | Normal | Normal | Normal | More spawns at night |

- **Winter is the heart of it.** Crops stop growing outside, nights are cold, and more mobs spawn. Players who stocked food, fuel and warm clothes in autumn are fine; players who did not must improvise. This is the "deliberate" loop: plan, prepare, endure.
- **Greenhouses.** Crops still grow in winter if they have a roof, light and a heat source nearby. This gives players a building project and a reason to understand the temperature model.
- **Day length stays normal.** Playing in long dark nights is more annoying than immersive. Seasonal day length (long summer days, long winter nights) exists as a config option, **off by default**.

### Showing seasons to vanilla clients

Two methods work together.

**1. Seasonal biome variants (main method).** Each temperate biome gets four datapack variants, for example `primordial:forest_spring`, `forest_summer`, `forest_autumn` and `forest_winter`. Datapack biomes are sent to vanilla clients when they join, so no resource pack is needed.

- Each variant sets its own temperature, grass, foliage, water and sky colors, and precipitation. Clients then show autumn leaves, snowfall instead of rain in winter, and green spring grass.
- At a season change, the server swaps each chunk's biome to the new variant, the same way `/fillbiome` works, and sends the chunk's new biomes to nearby players. This is cheap: biomes are stored at a coarse 4×4×4 resolution, and only the biome data is resent, not the blocks.
- To avoid a lag spike, loaded chunks are converted a few per tick over a minute or two. Unloaded chunks are not touched: each chunk stores the season it was last converted to, and is updated when it next loads.
- Vanilla uses biome temperature for snow and ice. In winter variants, snowfall places snow layers and freezes water by itself, and the season's temperature offset in the temperature model can come straight from the variant.
- Each variant can have its own mob spawn list, which gives seasonal spawns for free (for example more Strays in winter forests).
- Variants are generated by a script from the vanilla biome files, for temperate biomes only. Deserts, oceans, the Nether and the End stay as they are. Already-snowy biomes may only need a summer thaw variant.

Things to handle:

- F3 and `/locate` show the variant name (`forest_winter`). Commands and the Primordial code should treat all four as the same biome.
- The Adventuring Time advancement and biome tags (used by vanilla for spawns, structures and features) need the variants added, or visiting `forest_winter` will not count as visiting a forest.
- World generation always uses the base biome, so new terrain is unchanged and only the biome label is swapped afterwards.

**2. Snow layers and melting (alongside).** Vanilla snow only builds up during snowfall and never melts by season. The server adds the rest:

- At the start of winter, it gradually places thin snow layers on exposed ground and freezes still water in cold areas, so winter arrives even before the first snowfall.
- In spring, it melts snow layers and ice that were not placed by players, so the thaw is visible.
- Both run a few blocks per tick around players to keep the cost low.

An optional resource pack could add more later (custom sounds, seasonal textures), but it is not needed.

---

## 14. Pacing and consequences

### Death

Death should hurt without erasing progress.

- **Keep XP level** (and so max health). Losing health on death would make a bad run spiral.
- **Lose progress inside the current level**, and items drop as in vanilla. The real cost is the trip back and the risk to your gear.
- **Wounded** (respawning with half health and no regeneration for a while) is not built.

### XP and progression

- XP needed per level follows vanilla up to 30. After that each level costs a flat 120 XP plus 4 per level above 30, so level 80 needs about 12,500 XP in total. That is less than vanilla's 18,020, because levels are no longer spent.
- Mob XP scales with mob level: `× (1 + 0.02 × (level − 1))`, so a level 1 mob gives vanilla XP and a level 80 mob about 2.6×, times the mob's rarity multiplier (section 5). Pushing outward is the fast way to grow.
- Kill XP goes straight to every player who helped, each at their own level difference, and repairs Mending gear first; mending never takes a whole level.

### XP by level difference

Like in MMOs, mobs far below your level stop giving XP. This keeps players moving outward and makes XP farms near spawn useless once you outgrow them.

The difference is `mob level − your level`. "Gray" starts at `5 + your level ÷ 10` levels below you (6 at level 10, 9 at level 40, 13 at level 80).

| Mob compared to you | Color | XP |
|---|---|---|
| 5 or more levels above | Red | ×1.25 |
| 3–4 above | Orange | ×1.15–1.20 |
| 2 below to 2 above | Yellow | ×1 (×1.05–1.10 when above) |
| More than 2 below, not yet gray | Green | Falls evenly from ×1 to ×0 |
| Gray threshold or further below | Gray | No XP |

Higher mobs give `+5%` XP per level above you, up to `+25%`. The same colors are used for the level range on zone banners and for the "Level 40" part of mob nameplates (the mob's name keeps its rarity color). Pets use their own level for this.

Gray mobs drop **no shards**. They still drop modified items, at the mob's own level, so the gear is of little use to you; it takes no shards and doesn't scrap into fragments, so farming low mobs can't feed the shard economy. In a group, each helper is judged at their own level. `gray_mob_drops` turns their modified items off.

Area fatigue (section 7) still applies on top, for farms built in high-level zones.

**XP from other sources** (mining, smelting, breeding, trading) is left uncapped. Mob kills are the main source at higher levels: at level 50 a level-50 zombie gives about 10 XP and the next level costs 200 XP (about 20 kills). At level 80, a zombie gives about 13 XP and a level costs 320. Non-combat XP stays flat. An AFK kelp-smelting farm gives roughly 100 XP an hour, about half a level at level 50, and trading halls are limited by villager restocks.
### Enchanting and repairs

Enchanting and anvils need a minimum level, as in vanilla, but **never spend levels**. The cost moves to materials:

| Action | Vanilla cost | Primordial cost |
|---|---|---|
| Enchanting table, option 1 / 2 / 3 | 1 / 2 / 3 Lapis + 1 / 2 / 3 levels | **20 / 40 / 60 Lapis**, no levels |
| Anvil repair with material | 1 material per 25% durability + levels | **3 materials per 25%**, no levels |
| Anvil combining and renaming | Levels | Level requirement only |

The prior-work penalty and the "Too Expensive!" limit stay, so an item cannot be reworked forever.

### Durability and broken items

Items are **never destroyed** by running out of durability. At 0 durability an item becomes **Broken** instead, like vanilla Elytra:

- Its name shows a red **[Broken]** tag and its lore says it must be repaired.
- It gives **no benefits** until repaired above 0: armor gives no armor, toughness or insulation; weapons hit like a bare hand; tools mine like a bare hand; bows and crossbows cannot shoot; and all modifiers are inactive.
- Broken items **cannot be scrapped** in a grindstone. Repair first, then scrap.
- It works normally again as soon as repairs (anvil, crafting grid or Mending) bring durability above 0.

This makes gear something to maintain rather than replace. Nobody loses a shard-perfected Epic to bad luck, but neglect still has a cost: the item stops working when you need it, and repairs cost three times more material.

### Item level and modifier values

Item level (the level of the mob or chest region an item came from) is stored on the item and shown in its lore. It also decides how strong its modifiers roll:

```
value = min + (max − min) × random(0.5 × item level / 80, 0.5 + 0.5 × item level / 80)
```

A level 10 item rolls in the lower half of each modifier's range; a level 80 item rolls in the upper half. Veterans get a reason to push to the frontier even after they own Epic items: a level 80 Epic is far better than a level 20 one.

### Travel and the frontier

- Because the Nether starts at level 40 and covers 8 blocks for every 1, Nether travel is the fast but dangerous road to the frontier. Early players walk; experienced players risk the Nether.
- Chest loot rarity follows distance, so exploring far structures is the main source of good items.

---

## 15. Reasons to come back

Ideas that give experienced players new goals, roughly in order of value for effort.

1. **Elite encounters (built).** Each Epic mob is rare and announced to players within 48 blocks ("Level 63 Freezing Stray hunts nearby"), and its death is announced in chat. Killing one guarantees a modified item and gives ×6 drop chances. Players hunt them deliberately.
2. **Perfecting gear.** Shards, rerolls and item level make "my perfect boots" a long-term project: the right five modifiers, rolled high, on a high-level item.
3. **Seasonal expeditions.** Some places are only safe in some seasons: deserts in winter, snowy mountains in summer. Players plan trips around the calendar.
4. **Named items.** When a modified item reaches Epic, its lore records who improved it and where it dropped ("Found at level 72, east frontier"). Trading these becomes meaningful on multiplayer servers.
5. **Frontier records.** A scoreboard stat for the farthest distance each player has survived a full night. Lightweight bragging rights.
6. **Seasonal events (later).** A rare winter-only Epic mob, or summer heat waves, once the base systems are stable.

### Things to avoid

- Food spoilage on every item, thirst bars and other upkeep that adds chores without decisions.
- Making the area around spawn dangerous. New players and builders need a safe home.
- Modifiers that are strictly better with no trade-off on the same slot; keep armor-versus-insulation choices real.

---

## 16. Difficulty presets

Not built. There is one set of defaults, the game as designed in this document; servers change any value they want (section 17).

---

## 17. Configuration

### Files

Config lives in `config/primordial/`, one file per system, so each system can be read, changed and shared on its own.

| File | Contains |
|---|---|
| `primordial.json` | Which systems are on, config version |
| `levels.json` | Level curves per dimension, zones, mob health/damage scaling, XP by level difference, which mobs get levels |
| `player.json` | Health range, XP curve, death penalty, elytra |
| `rarity.json` | Modifier counts per tier, rarity chances by level |
| `item_modifiers.json` | Every item modifier: values, weight, allowed items |
| `mob_modifiers.json` | Every mob modifier: values, weight, allowed mobs |
| `temperature.json` | Temperature model, insulation points, wetness, Freezing, heat stroke |
| `seasons.json` | Season length, effects per season, biome variants, snow and melt |
| `loot.json` | Item drops, chest loot, shards, scrapping, area fatigue |
| `enchanting.json` | Lapis and repair costs, broken items |
| `hud.json` | Scoreboard lines and colors |

**Format: JSON.** Minecraft already ships the Gson library, so there are no extra dependencies, and JSON is easy for both the mod and a web editor to read and write. Each file has a `$schema` line pointing to a JSON Schema generated from the mod's code. Editors such as VS Code then show descriptions, valid ranges and autocomplete as you type.

### Defaults and overrides

Values are resolved in two layers. A later layer wins:

1. **Built-in defaults** in the mod.
2. **Server overrides**: any value written in the system files.

The system files only need to contain the values a server actually changes. A file with just `{ "mob_health_per_level": 0.03 }` is valid; everything else comes from the defaults. This keeps configs small, and updating the mod brings in new defaults without overwriting the server's choices.

Example `primordial.json`:

```json
{
  "$schema": "./schema/primordial.schema.json",
  "config_version": 1,
  "systems": { "temperature": true, "seasons": true, "levels": true, "loot": true }
}
```

### Loading and checking

- `/primordial reload` reloads config without a restart. Its reply names the changes that only apply after a restart (`enchanting.max_rank`, and an item modifier's `weight`, `ranks` or `rolls_on`, since enchantments are built at start-up) and says when zone settings changed, which apply after `/primordial zone rebuild`.
- Every value is checked against its allowed range when loaded. A bad value logs a clear warning naming the file and key, and falls back to the default instead of crashing the server.
- At start-up the server warns about any modifier or enchantment id the code uses that the config or registry doesn't have.
- `/primordial config` lists every value the server has overridden.
- `config_version` lets future versions of the mod migrate old files automatically.

### Config editor

A small **web page** to edit config without writing JSON.

- **One HTML file** in the repository (`tools/config-editor/index.html`). It opens in any browser, needs no install and no server, and works offline.
- It reads the same JSON Schemas the mod generates, so every setting the mod adds shows up in the editor automatically, with its description, range and unit.
- Changed values are highlighted, with the default shown next to them and a reset button.
- **Tabs per system** (Levels, Player, Temperature...). The modifier tabs show the item and mob compatibility grids as checkboxes, like the spreadsheet.
- **Load** an existing `config/primordial` folder (drag and drop) and **export** only the files that differ from the defaults, as a zip, ready to drop into the server.
- Later, the same page could be published as an artifact or GitHub Pages site so server owners can use it without cloning the repo.

An in-game editor (a chest menu opened with `/primordial config`) is possible on vanilla clients but much more work; it can come later if needed.

### Development pipeline

The spreadsheet stays as the developer's design tool and is not shipped. A small script exports its sheets to the built-in default config files, so balance changes are made in one place:

```
modifiers.xlsx  →  export script  →  src/main/resources/data/primordial/defaults/*.json
```

---

## 18. World permanence

Primordial permanently changes any world it runs in. Removing the mod from an existing world is not supported, and errors after removal are accepted. Things that would break or be left behind:

- Chunks store seasonal biome variants (`primordial:forest_winter` and so on). Without the mod, those biomes are unknown.
- Items carry Primordial data: modifiers, item level, Broken state, and custom shards.
- Mobs and pets store their level and modifiers; player data stores temperature and wetness.
- Snow layers and ice placed by seasons stay where they are.

Because of this, server owners should **back up the world before installing**. The README and the mod's first-start log message say so.

---

## 19. Advancements

Advancements are the main way new players learn Primordial. Each one teaches one thing: its **description says what to do or what the system means**, and completing it shows the usual toast. The first advancements in each tab are easy and happen naturally in the first hours; later ones become goals and challenges for experienced players.

### How it works on vanilla clients

- Advancements are data files inside the mod (`data/primordial/advancement/...`). The server sends them to players, so they show up in the normal advancements screen as **three new tabs**, with no client mod or resource pack.
- Where a vanilla trigger fits (changing dimension, crafting, killing a mob, an item entering the inventory), it is used directly. Everything else (temperature, insulation, season, zones) uses an `impossible` criterion that the mod grants from code when the condition is met.
- When an advancement is granted, the mod also sends a one-line **tip** in chat, in gray, with the practical detail that doesn't fit in the description. Example: *"Tip: Insulation also traps heat. Take warm clothes off in hot places."*
- Rewards are small items (shard fragments, Lapis) or nothing. No XP rewards, because XP is now health.

Frames: **task** (normal), **goal** (rounded, a milestone), **challenge** (spiky, purple toast, for veterans). Hidden advancements are marked; they only show once earned.

### Tab 1: Survival (temperature, seasons, gear)

Root: **Primordial: Survival** · "The world has weather now. Dress for it." · granted on first join · icon Campfire · background Snow.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `survival/chilly` | A Chill in the Air | Feel your body temperature drop to Chilly. Watch the scoreboard. | Body state Chilly or colder | task | root |
| `survival/warm_up` | Warm Hands | Warm up from Cold next to a campfire, furnace or other heat source | Leave Cold while within 5 blocks of a heat source | task | chilly |
| `survival/frozen` | Frostbite | Get the Freezing effect, from cold or from a Freezing mob | Freezing effect applied | task | chilly |
| `survival/warm` | Breaking a Sweat | Feel your body temperature rise to Hot | Body state Hot | task | root |
| `survival/heat_stroke` | Heat Stroke | Overheat until heat stroke blinds you. Shade, water or lighter clothes help | Heat stroke starts | task | warm |
| `survival/cave_shelter` | Cool Down Below | Shelter underground, where temperature stays mild all year | Go from Hot or Cold to Comfortable while below Y 40 | task | warm |
| `survival/wet` | Caught in the Rain | Get Wet. Wet clothes keep you warm only half as well | Wetness state Wet | task | root |
| `survival/drenched` | Soaked to the Bone | Get Drenched. Now your clothes make you colder | Wetness state Drenched | task | wet |
| `survival/dry_off` | Drip Dry | Dry off from Soaked to Dry | Wetness Soaked → Dry within one life | task | drenched |
| `survival/dressed_warm` | Bundled Up | Reach High insulation (60%). Leather insulates; most metal armor doesn't | Effective insulation ≥ 60% | goal | wet |
| `survival/best_dressed` | Dressed for the End of the World | Reach Best insulation (80%) | Effective insulation ≥ 80% | challenge | dressed_warm |
| `survival/season_change` | The Turning Year | Live through a change of season | Online when the season changes | task | root |
| `survival/first_winter` | Winter Is Here | Crops stop growing outside in winter. Hope you stocked up | First day of Winter while online | task | season_change |
| `survival/greenhouse` | Greenhouse | Harvest a fully grown crop in winter. Crops grow under a roof with light and heat | Break a mature crop during Winter | goal | first_winter |
| `survival/full_year` | Full Circle | Be online for all four seasons | Has seen Spring, Summer, Autumn and Winter | challenge | first_winter |
| `survival/broken` | Wear and Tear | Use an item until it Breaks. It isn't gone, but it does nothing until repaired | An item in the player's inventory becomes Broken | task | root |
| `survival/repaired` | Good as New | Repair a Broken item | Repair an item from 0 durability | task | broken |
| `survival/enchant` | Lapis, Not Levels | Enchant an item. Enchanting costs Lapis now, never levels | `enchanted_item` | task | root |

### Tab 2: Frontier (levels, mobs, pets)

Root: **Primordial: Frontier** · "The further you go, the harder it gets." · granted on first join · icon Compass · background Stone.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `frontier/level_10` | Beyond the Walls | Enter a zone with level 10 mobs. Zones get more dangerous the further you go from spawn | Zone range reaches 10 | task | root |
| `frontier/level_40` | Frontier | Enter a zone with level 40 mobs | Zone range reaches 40 | goal | level_10 |
| `frontier/level_80` | Edge of the World | Reach a level 80 zone in the Overworld | Overworld zone range reaches 80 | challenge | level_40 |
| `frontier/nether` | Into the Fire | Enter the Nether, where mobs start at level 40 | `changed_dimension` to the Nether | task | level_10 |
| `frontier/end` | The Far End | Enter the End, where mobs start at level 70 | `changed_dimension` to the End | goal | nether |
| `frontier/player_10` | Growing Stronger | Reach XP level 10. Every few levels gives you another heart | XP level ≥ 10 | task | root |
| `frontier/player_40` | Seasoned Survivor | Reach XP level 40 | XP level ≥ 40 | goal | player_10 |
| `frontier/player_80` | Primordial | Reach XP level 80 and 20 hearts | XP level 80 | challenge | player_40 |
| `frontier/explorer` | Explorer | Discover 10 zones. The banner shows each zone's level range | 10 zones discovered | task | root |
| `frontier/cartographer` | Cartographer | Discover 50 zones | 50 zones discovered | goal | explorer |
| `frontier/gray_mob` | Beneath You | Kill a mob so far below your level that it gives no XP. Gray means move on | Kill a gray mob | task (hidden) | root |
| `frontier/death` | Learn From It | Die and respawn. You keep your level, but not your gear | Respawn | task | root |
| `frontier/uncommon_mob` | Something's Different | Kill an Uncommon mob. Its name shows its modifiers | Kill a mob with rarity ≥ Uncommon | task | root |
| `frontier/rare_mob` | Rare Breed | Kill a Rare mob | Kill a Rare mob | task | uncommon_mob |
| `frontier/epic_mob` | Elite Hunter | Kill an Epic mob | Kill an Epic mob | goal | rare_mob |
| `frontier/epic_80` | Apex Predator | Kill a level 80 Epic mob | Kill an Epic mob of level 80 | challenge | epic_mob |
| `frontier/freezing_mob` | Cold Shoulder | Survive a hit from a Freezing mob. Its attacks chill you | Hit by a mob with the Freezing modifier | task | uncommon_mob |
| `frontier/pet_level` | Loyal Friend | Your tamed pet earns its first level. Pets level up by fighting with you | A pet owned by the player gains a level | task | root |
| `frontier/pet_20` | Pack Leader | Raise a pet to level 20 | Owned pet level ≥ 20 | goal | pet_level |
| `frontier/pet_80` | Old Faithful | Raise a pet to level 80 | Owned pet level 80 | challenge | pet_20 |
| `frontier/fatigue` | Diminishing Returns | Kill so many mobs in one place that drops and XP fall by half. Move on to find fresh hunting grounds | Area fatigue at the kill location ≥ 50% | task (hidden) | root |

### Tab 3: Treasure (rarity, shards, scrapping)

Root: **Primordial: Treasure** · "Every item has a story." · granted when the player first picks up a modified item · icon Amethyst Shard · background Amethyst Block.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `treasure/uncommon` | Not So Common | Find an Uncommon item. Its lore lists its modifiers and item level | `inventory_changed` with an Uncommon item | task | root |
| `treasure/rare` | Rare Find | Find a Rare item | Rare item in inventory | task | uncommon |
| `treasure/epic` | Epic Loot | Find an Epic item | Epic item in inventory | goal | rare |
| `treasure/epic_set` | Fully Kitted | Wear four Epic armor pieces at once | All four armor slots Epic | challenge | epic |
| `treasure/high_item_level` | Frontier Forged | Find an item of item level 60 or higher. Higher item levels roll stronger modifiers | Item level ≥ 60 in inventory | goal | rare |
| `treasure/shard` | Shiny! | Get a shard from a mob or a chest | Any Primordial shard in inventory | task | root |
| `treasure/tides` | Rising Tide | Use a Shard of Tides to add a modifier to an Uncommon item | Shard of Tides applied | task | shard |
| `treasure/upgrade` | Ascension | Push an item up a rarity tier with a shard | Item rarity rises from a shard | goal | tides |
| `treasure/resonance` | Resonance | Turn a Rare item Epic with a Shard of Resonance | Rare → Epic with Shard of Resonance | goal | upgrade |
| `treasure/echoes` | Echoes of Perfection | Reroll a modifier on an Epic item with a Shard of Echoes | Shard of Echoes applied | challenge | resonance |
| `treasure/scrap` | Scrapper | Break down a modified item in a grindstone | Scrap an item | task | root |
| `treasure/fragments` | Nine Pieces | Craft a shard from nine fragments | `recipe_crafted` for any shard | task | scrap |
| `treasure/lucky_scrap` | Lucky Break | Get a whole shard from the grindstone | Whole shard from scrapping | task (hidden) | scrap |

### Totals

55 advancements: 3 roots, 32 tasks (3 hidden), 12 goals and 8 challenges, about 18 per tab. Each tab is smaller than vanilla's Adventure tab, so it stays readable.

### Note on Best insulation

Best insulation (80%) needs 40 points. It is reachable only with high-level Insulated leather (+7 per piece, section 8), which makes Dressed for the End of the World a real veteran challenge.

---

## 20. Optional extras

Quality-of-life ideas, parked for now. Revisit after the core systems are built:

- A guide book given on first join, as a reference alongside the advancements (section 19).
- `/primordial info` showing your temperature, wetness, insulation, current zone and season in chat.
- A warning in chat or on the action bar when equipped gear is close to Broken.
- Admin commands: set season, set a player's temperature, spawn a mob with a given level and modifiers, give shards.
- Seasons pause while no players are online.
- A performance check (`/primordial debug`) showing time spent per system each tick.

---

## 21. Open questions

None. The build order is in [devplan.md](devplan.md).
