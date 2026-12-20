# Primordial: Core Design Document

Primordial is a server-side Fabric mod that adds seasons, a survival temperature system, mob and item rarity with modifiers, and a wild that calms down as players settle it. Everything runs on the server and works with unmodded vanilla clients.

## Contents

1. [Design principles](#1-design-principles)
2. [Rarity](#2-rarity)
3. [Item modifiers](#3-item-modifiers)
4. [Mob modifiers](#4-mob-modifiers)
5. [Danger](#5-danger)
6. [Player health](#6-player-health)
7. [Loot and area fatigue](#7-loot-and-area-fatigue)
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
22. [Wolves](#22-wolves)
23. [Villager quests](#23-villager-quests)
24. [Food](#24-food)

The modifier list, insulation values and rarity tables live in [`modifiers.xlsx`](modifiers.xlsx).

---

## 1. Design principles

- Common, Uncommon, Rare, Epic and Legendary are shared rarity tiers for items and mobs.
- A mob's rarity decides how many modifiers it has. An item's rarity follows the sum of its enchantment ranks.
- There are no levels. Health, XP and enchanting work as in vanilla.
- The wild is dangerous, and it calms down where players spend time. Chunks players have lived in for hours spawn few modified mobs; the area around world spawn spawns none.
- Rare and stronger mobs are rare events with real rewards: enchanted books, and for Legendary mobs a guaranteed prize.
- Equipment provides whole-number insulation points, which combine into an insulation percentage. There are no separate cold or heat resistance values or modifiers.
- Wetness reduces insulation, and can push it negative.
- Armor is not automatically the best survival clothing. Equipment trades combat strength against environmental protection.
- Every value, threshold and probability is configurable.
- All systems are server-authoritative and compatible with vanilla clients.
- Primordial permanently changes the world it runs in (section 18). Removing it is not supported.
- Every value has one default and can be overridden per server (section 17).

### Design direction

Primordial is a slower, more deliberate way to play Minecraft. Seasons and temperature make the world feel alive and give everyday play stakes. Rare mobs, enchantment ranks up to X and Legendary hunts give experienced players new goals in a game they already know.

**Pillars**

1. **Time matters.** The year turns, and winter is coming. Players plan ahead: food, fuel, clothing, shelter.
2. **The wild is the difficulty dial.** Players choose their risk by choosing where to go. Home is safe because they live there; unvisited land pays better and can kill you.
3. **Preparation beats grinding.** Most dangers can be avoided by packing the right gear, food and timing, not by having higher numbers.
4. **Consequences, not punishment.** Mistakes cost something real (items, time, a wasted expedition), but never wipe out hours of progress.
5. **Loot is worth looking at.** An item's name colour shows its rarity at a glance, and its lore shows what each enchantment does.
6. **Readable on a vanilla client.** Everything a player needs to decide is visible through names, lore, the scoreboard or the world itself.

**Guardrails: slow, never tedious**

- Every slowdown must create a decision, not a wait. Winter asks "did you prepare?", not "wait 2 hours".
- No per-item timers or inventory chores, such as food spoilage on every stack.
- Systems explain themselves in game. A player should never need a wiki to survive their first winter.
- Nothing forces a playstyle. Builders near spawn can avoid the frontier and still enjoy seasons.

---

## 2. Rarity

Items and mobs share five rarity tiers. The first four reuse Minecraft's own rarity names and colors; Legendary is our own orange.

| Rarity    | Color        | Mob modifiers | Item: sum of enchantment ranks |
|-----------|--------------|--------------:|-------------------------------:|
| Common    | White        | 0             | 0                              |
| Uncommon  | Yellow       | 1–2           | 1–9                            |
| Rare      | Aqua         | 3–4           | 10–19                          |
| Epic      | Light purple | exactly 5     | 20–34                          |
| Legendary | Orange       | 6             | 35 or more                     |

- A mob's rarity is rolled once when it spawns and stored on it (section 5). An element only counts when it fills a modifier slot.
- An item's rarity follows the **sum of its enchantment ranks**, vanilla and Primordial alike, curses excluded: Sharpness V and Unbreaking III make 8, Uncommon. Enchanted books follow the same rule, so a book's name colour shows how good it is. The thresholds are configurable (`rarity.item_rare_from` and so on).
- Ranks go up to X, and an item holds at most 10 enchantments.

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

A modified mob shows its name and modifiers on one line, using the mob's normal custom name:

> **Zombie** (Hasted, Regenerating, Vampiric)

- "Zombie" uses the mob's rarity color; the modifier list is white.
- Uncommon and rarer mobs give off big dust particles in their rarity color, seen from 32 blocks: a faint mote for Uncommon, an aura for Rare, a denser one for Epic, and for Legendary an orange ring at its feet with rising sparks.
- The modifier names shown must match the modifiers actually applied.
- A vanilla nameplate can only show one line. A second line would need an extra text-display entity riding every mob, so it is not used.
- Legendary mobs have a generated name instead of their mob name (section 5), and a boss bar.

---

## 5. Danger

There are no mob levels. How dangerous an area is depends on how much time players have spent there.

### Settled and wild chunks

Vanilla records for every chunk how long players have spent near it (its *inhabited time*, the same counter vanilla's regional difficulty uses), and saves it with the world. Primordial reads it the other way round: the more time players spend in a chunk, the **safer** it gets.

```
settled = min(1, inhabited hours / settle_hours)         settle_hours default 10
danger  = max(dimension floor, (1 − settled) ^ settle_curve)
```

- A chunk nobody has visited has danger 1, the most dangerous.
- After `settle_hours` of play nearby, a chunk is fully settled. In the Overworld that is danger 0: only Common mobs.
- **Spawn area.** Chunks within `spawn_safe_radius_chunks` (default 5) of world spawn are always fully settled, whatever their inhabited time: no modified mobs at all.
- **Nether and End** never fully settle. Their danger has a floor (`nether_danger_floor` 0.5, `end_danger_floor` 0.75).

### Rarity chances

When a mob spawns naturally, its rarity is rolled from the danger at its spawn position. Rare and stronger chances are also multiplied by area fatigue (section 7):

| Rarity | Chance at danger 1 |
|---|---:|
| Uncommon | 30% |
| Rare | 8% |
| Epic | 1.5% |
| Legendary | see below |

Each chance scales with danger, so a half-settled chunk has half the odds. All chances are configurable (`rarity.json`).

### Which mobs

- Every mob that can deal damage to a player can roll a rarity: hostile mobs, neutral mobs and bosses. Harmless neutral mobs (Bee, Llama, Dolphin, Panda, Pufferfish) stay Common.
- Only **natural spawns** roll. Mobs from spawners and trial spawners, spawn eggs, breeding, commands and conversions (a zombie villager cured, a pig struck by lightning) never do; a converting mob keeps the rarity it had.
- Rarity is rolled once and stored on the mob, so reloading a chunk or restarting the server never rerolls it.
- **Rare and stronger mobs never despawn.** Walking away to make them despawn and respawn as a new roll doesn't work.

### Health and damage

Common and Uncommon mobs have vanilla health and damage; their modifiers change them. Rare and stronger mobs are tougher:

| Rarity | Health | Damage |
|---|---:|---:|
| Rare | ×2 | ×1.2 |
| Epic | ×3 | ×1.4 |
| Legendary | ×6 | ×1.6 |

Modifiers such as Hulking apply on top. Kill XP is ×1.5 for Uncommon, ×3 for Rare, ×6 for Epic and ×10 for Legendary mobs, before area fatigue.

### Legendary mobs

A Legendary mob is a rare hunt: a mob with six modifiers, a boss bar for players within 48 blocks, and a generated name from two word lists, such as **Gorefang, the Hollow Maw**.

- **Where.** Only in chunks with danger 0.9 or more (`legendary_min_danger`), outside the spawn area. Chance 0.2% at danger 1.
- **Reward.** It always drops a Legendary or Epic enchanted book with at least one enchantment at rank X (section 7).
- **One per region.** A region of 8×8 chunks can produce one Legendary every `legendary_cooldown_days` (default 3) in-game days. The cooldown is saved with the world.
- **A cap on Rare and stronger mobs.** A region holds at most `region_rare_cap` (default 4) living Rare or stronger mobs. Further spawns there roll no higher than Uncommon.
- **Farming doesn't pay.** Every way to farm them is closed: rolls happen once and are stored, Rare and stronger mobs don't despawn, the region cooldown and cap hold, staying in one place settles it, and area fatigue lowers the chances further.

---

## 6. Player health

Players have vanilla health: 20 HP. XP is the vanilla XP bar again, earned and spent as in vanilla. Vital items (+max health) add to it. Ironman players live with half their max health (`ironman_health_mult`).

---

## 7. Loot and area fatigue

### Enchanted books from mobs

Rare and stronger mobs sometimes drop an enchanted book:

| Mob | Book chance | Book rarity |
|---|---:|---|
| Rare | 10% | Uncommon or Rare |
| Epic | 35% | Rare or Epic |
| Legendary | always, with one enchantment at rank X | Epic or Legendary |

- A book's enchantments are rolled until its rank sum lands in its rarity (section 2), on enchantments that can roll on some item.
- **One drop per mob.** The book lands on the ground like any drop; anyone can pick it up. Kill XP drops as vanilla orbs.
- **Player kills only.** As with vanilla kill XP, a player (or their tamed wolf) must have hurt the mob shortly before it died. Mobs nobody fought drop no books.
- Vanilla drops are never changed or reduced. Gunpowder, bone and iron farms keep working.
- Mobs drop gear only the vanilla way, from what they wear. Enchanted gear comes from chests, the enchanting table and books.

### Chest loot

Chests can hold enchanted gear and books. Their rarity follows the danger where the chest is, so far, unvisited structures hold the best loot.

### Area fatigue

Area fatigue stops XP farms and Rare-mob farms. It covers:

- **All XP from killing mobs.** XP from ores, smelting, breeding, trading and fishing is not affected.
- **Rare, Epic and Legendary spawn chances** in the area.
- **Book drops** from Rare and stronger mobs.

How it works:

- The server counts mob deaths in each small area (default: a 32-block radius) over a rolling window (default: 60 minutes). The count is shared by all players. A kill counts where the mob spawned, so luring mobs elsewhere doesn't help, and the count is saved with the world. Only hostile kills a player took part in count; raids don't.
- Each recent kill lowers XP, rarity chances and drop chances by 10% (`fatigue_per_kill`), down to zero. A farm reaches zero after ten kills.
- Mobs from spawners count toward fatigue like any other, and never roll a rarity.
- Fatigue fades as the window rolls on, so an area recovers after an hour without kills. Players who roam and fight in different places never notice it.

---

## 8. Temperature, insulation and wetness

Insulation and wetness are part of one temperature simulation. The temperature system decides the environmental temperature; insulation and wetness decide what the player feels, and the body follows that.

### Temperature model

Temperature is in °C, for both the environment and the player's body. 15 °C is comfortable; cold damage starts at −28 °C and heat stroke at 40 °C.

**Environment temperature** is the sum of:

| Factor | Effect |
|---|---|
| Biome | From the biome table below, as on an autumn day. Biomes not in it (modded ones) follow vanilla's base temperature: snowy −40, plains 15, desert 35. Nether 30, End −50 |
| Season | Winter −10, spring and autumn 0, summer +10 (section 13) |
| Time of day | Night −5 on the surface; deserts, badlands and savannas −15 at night |
| Weather | Rain −2, snow −5, thunderstorm −3 |
| Altitude | −1 per 8 blocks above Y 100 |
| Underground | Below Y 40 with no sky, temperature moves halfway toward 15. Caves are shelter from both cold and heat |
| Heat sources | Campfire, fire, furnace, lava or magma within 5 blocks: up to +30, stronger the closer you are, but only up to 38 °C outside (`heat_source_max_c`). Where it's already hotter, they add nothing |
| Water | Standing in water −5, and wetness rises |

**Feels like** is the environment after what you wear, and the **body temperature** closes 5% of the gap to it every second:

```
warmth = positive insulation points × wetness multiplier
shield = negative insulation points, as a positive number

below 15 °C:  feels like = environment + warmth, at most 15
above 15 °C:  feels like = environment − shield, at least 15, + 0.2 × warmth
```

- Each warm point keeps 1 °C of cold out, up to comfortable: full leather (50) keeps a −35 °C winter day comfortable.
- In heat, warm clothing traps 0.2 °C a point (`env_insulation_heat`). Leather in a summer desert causes heat stroke. Players change clothes for the climate, which is the main reason insulation and armor are separate.
- **Heat shielding.** Gold and netherite have negative points. Each keeps 1 °C of heat out, down to comfortable, but does nothing against cold. Gold and netherite let you stand next to lava; in it, you still burn. Bare, you get Hot next to lava but not heat stroke.
- Wetness only weakens warmth; a heat shield works wet or dry.
- The sidebar shows the felt temperature and the body's state, for example "−12°C Freezing".

**Biome table** (`biomes.json`, the Biomes sheet), °C on an autumn day in clear weather:

| °C | Biomes |
|---:|---|
| 30 | Badlands, Eroded Badlands, Desert |
| 28 | Wooded Badlands |
| 27 | Savanna |
| 25 | Savanna Plateau |
| 24 | Windswept Savanna |
| 22 | Jungle, Bamboo Jungle, Mangrove Swamp |
| 21 | Warm Ocean, Sparse Jungle |
| 20 | Sulfur Caves, Stony Peaks |
| 18 | Beach |
| 17 | Sunflower Plains, Meadow |
| 16 | Mushroom Fields, Lukewarm Ocean, Flower Forest, Cherry Grove, Swamp, Plains |
| 13 | Dripstone Caves |
| 12 | Lush Caves, Forest |
| 10 | Deep Dark, Dappled Forest, Deep Lukewarm Ocean, Dark Forest, Pale Garden, Birch Forest |
| 9 | Old Growth Birch Forest |
| 8 | River |
| 7 | Ocean |
| 5 | Deep Ocean |
| 2 | Cold Ocean |
| 0 | Deep Cold Ocean |
| −2 | Windswept Gravelly Hills |
| −4 | Stony Shore |
| −5 | Old Growth Pine Taiga, Old Growth Spruce Taiga |
| −7 | Windswept Hills |
| −8 | Taiga |
| −9 | Windswept Forest |
| −11 | Snowy Beach |
| −15 | Frozen River |
| −18 | Snowy Plains, Frozen Ocean |
| −20 | Deep Frozen Ocean |
| −22 | Ice Caves, Snowy Taiga |
| −24 | Grove |
| −25 | Ice Spikes |
| −27 | Snowy Slopes |
| −30 | Frozen Peaks, Jagged Peaks |

**Rain and snow** follow temperature: a seasonal biome snows in a season whose night is 0 °C or colder (biome + season − 5), and rains otherwise. In winter, everything from Forest (12 °C) down snows, while Plains, Meadow, Flower Forest and Swamp get rain. Taigas and windswept hills also snow in spring and autumn. Snow melts where it rains.

| Body temperature | State | Effect |
|---:|---|---|
| below −10 °C | Freezing | Slower movement and mining; hunger drains faster. At −28 °C or colder, the Freezing effect and cold damage |
| −10 to 5 °C | Cold | Slower movement and mining; hunger drains faster |
| 5 to 25 °C | Comfortable | None |
| 25 to 32 °C | Warm | Hunger drains faster |
| 32 °C and up | Hot | Slower attacks; hunger drains faster; text turns red. At 40 °C or hotter, Blindness, then heat stroke damage (section 10) |

### Insulation points

Each wearable piece gives a whole number of **insulation points**, set on the ARMOR REBALANCE sheet. One point keeps 1 °C of cold out; a negative point keeps 1 °C of heat out. Defaults:

| Set | Head / Chest / Legs / Feet | Points | Role |
|---|---|---:|---|
| Leather | 12 / 16 / 13 / 9 | 50 | Best for the cold; heat stroke in the desert |
| Copper | 4 / 6 / 5 / 3 | 18 | Some warmth |
| Diamond | 2 / 4 / 3 / 2 | 11 | Short trips in the cold |
| Iron | 1 / 3 / 2 / 1 | 7 | Short trips in the cold |
| Chainmail | 0 / 0 / 0 / 0 | 0 | Neither |
| Gold | −8 / −12 / −10 / −7 | −37 | The Nether and the desert |
| Netherite | −12 / −16 / −13 / −9 | −50 | Stand next to lava |

Turtle Shell gives 8 and Elytra gives 1. The Insulated enchantment adds +1 to +10 points per piece and Permeable takes 1 to 10 away, by rank. Each piece's lore shows its total, for example "+16 Insulation"; negative totals show in red.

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
warmth = insulation points × wetness multiplier
```

Example: full leather (50 points) when Wet keeps `50 × 0.50 = 25` °C of cold out. A Drenched player has negative warmth, so they feel colder than an unprotected player.

### Drying

Wetness decreases through natural drying over time, standing near heat sources, shelter, dry weather and other configurable effects. Drying speed depends on the surrounding conditions.

### How it plays out

- High insulation protects against cold; low insulation gives limited protection.
- Wet equipment becomes less effective, and Drenched equipment speeds up heat loss.
- Heat sources help players recover from cold.
- Specialized equipment makes otherwise deadly regions survivable.

Where a full set settles and seconds from a comfortable body to that state (default config, standing still, dry, no Insulated or Permeable enchantments; "next to lava" is the full heat source, which stops at 38 °C):

| Place | Outside | None | Leather | Chainmail | Copper | Iron | Gold | Diamond | Netherite |
|---|---:|---|---|---|---|---|---|---|---|
| Desert, summer day | 40°C | 40°C Hot 23s | 50°C Hot 13s, heat stroke 25s | 40°C Hot 23s | 44°C Hot 18s, heat stroke 41s | 41°C Hot 21s, heat stroke 58s | 15°C Comfortable | 42°C Hot 20s, heat stroke 50s | 15°C Comfortable |
| Desert, spring day | 30°C | 30°C Warm 22s | 40°C Hot 23s | 30°C Warm 22s | 34°C Hot 48s | 31°C Warm 19s | 15°C Comfortable | 32°C Hot 87s | 15°C Comfortable |
| Jungle, summer day | 32°C | 32°C Hot | 42°C Hot 20s, heat stroke 51s | 32°C Hot | 36°C Hot 35s | 33°C Hot 51s | 15°C Comfortable | 34°C Hot 43s | 15°C Comfortable |
| Badlands, summer day | 40°C | 40°C Hot 23s | 50°C Hot 13s, heat stroke 25s | 40°C Hot 23s | 44°C Hot 18s, heat stroke 41s | 41°C Hot 21s, heat stroke 58s | 15°C Comfortable | 42°C Hot 20s, heat stroke 50s | 15°C Comfortable |
| Nether | 30°C | 30°C Warm 22s | 40°C Hot 23s | 30°C Warm 22s | 34°C Hot 48s | 31°C Warm 19s | 15°C Comfortable | 32°C Hot 87s | 15°C Comfortable |
| Nether, next to lava | 38°C | 38°C Hot 27s | 48°C Hot 15s, heat stroke 28s | 38°C Hot 27s | 42°C Hot 20s, heat stroke 55s | 39°C Hot 24s | 15°C Comfortable | 40°C Hot 22s, heat stroke 95s | 15°C Comfortable |
| Snowy plains, winter night | −33°C | −33°C Freezing 15s, freezing damage 45s | 15°C Comfortable | −33°C Freezing 15s, freezing damage 45s | −15°C Freezing 35s | −26°C Freezing 19s | −33°C Freezing 15s, freezing damage 45s | −22°C Freezing 22s | −33°C Freezing 15s, freezing damage 45s |
| Ice spikes, winter day | −35°C | −35°C Freezing 14s, freezing damage 39s | 15°C Comfortable | −35°C Freezing 14s, freezing damage 39s | −17°C Freezing 30s | −28°C Freezing 17s | −35°C Freezing 14s, freezing damage 39s | −24°C Freezing 20s | −35°C Freezing 14s, freezing damage 39s |
| Ice spikes, winter night | −40°C | −40°C Freezing 12s, freezing damage 30s | 10°C Comfortable | −40°C Freezing 12s, freezing damage 30s | −22°C Freezing 22s | −33°C Freezing 15s, freezing damage 45s | −40°C Freezing 12s, freezing damage 30s | −29°C Freezing 17s, freezing damage 74s | −40°C Freezing 12s, freezing damage 30s |
| Frozen peaks, winter night (Y 200) | −57.5°C | −58°C Freezing 9s, freezing damage 18s | −8°C Cold 12s | −58°C Freezing 9s, freezing damage 18s | −40°C Freezing 12s, freezing damage 31s | −50°C Freezing 10s, freezing damage 21s | −58°C Freezing 9s, freezing damage 18s | −46°C Freezing 11s, freezing damage 24s | −58°C Freezing 9s, freezing damage 18s |

---

## 9. Freezing

Primordial uses the vanilla **Freezing** status effect (`minecraft:freezing`, added in 26.4; see the [wiki](https://minecraft.wiki/w/Freezing)). In vanilla it works as if the entity were in powder snow: movement slows to half over 140 ticks (7 seconds), then it takes 1.5 HP of freeze damage every 40 ticks (2 seconds). Being on fire counters it, and undead mobs are immune. Blazes, magma cubes and striders take extra damage from it.

- **Insulation decides Freezing, not leather.** Primordial removes the vanilla rule that any leather armor piece cancels the effect. Instead, effective insulation (after wetness) reduces how long Freezing lasts and how quickly it builds, by a configurable amount. Leather still matters through its insulation points.
- The **Freezing** mob modifier makes a mob's attacks apply the Freezing effect, with configurable chance, duration and cooldown.
- A Freezing hit also immediately lowers the victim's body temperature, so the attack actually chills the player rather than only applying a debuff.
- A body at −28 °C or colder gets the Freezing effect from the cold alone.
- While Freezing is active, cold exposure is worse: slower movement, impaired actions where appropriate, and higher risk of cold damage.
- Having the Freezing effect does not mean the player is at the most dangerous temperature.

### Avoiding a feedback loop

1. A Freezing attack causes an immediate temperature drop and applies the Freezing effect.
2. While the effect is active, it increases ongoing heat loss or slows recovery.
3. The temperature system alone decides whether the player reaches damaging cold thresholds.

---

## 10. Heat stroke

Heat stroke is the hot-side mirror of Freezing, with the same timing. It starts at a body temperature of 40 °C, inside the Hot state.

1. Hot climates, weather, nearby heat sources and high insulation raise body temperature.
2. When body temperature passes the heat stroke threshold, the player gets **Blindness** and heat stroke starts building.
3. After **140 ticks (7 seconds)** at or above the threshold, the player also takes damage every **40 ticks (2 seconds)** for as long as they stay above it, while Blindness continues.
4. Damage starts at **1.5 HP** per hit and grows with how far body temperature is above the threshold.
5. Heat stroke damage can never be higher than fire damage: at most **2 HP per 40 ticks** (1 HP per second).
6. While the player is on fire or in lava, heat stroke damage stops completely (section 11), but Blindness and the rising temperature continue.
7. The warning is the Temperature line on the scoreboard: red from Hot (32 °C), with the felt temperature next to it (section 12).

---

## 11. Temperature damage

One controller handles all temperature damage, so two systems never punish the same exposure.

- If the player is burning or in lava, vanilla fire and lava damage take priority, and heat stroke damage is suppressed.
- Temperature still rises normally while burning, and heat-related effects still apply.
- Once the player stops burning or leaves lava, heat stroke damage resumes if they are still above the threshold.
- The same rule applies to cold: while the player is taking vanilla freeze damage (the Freezing effect or powder snow), cold tick damage is suppressed.

---

## 12. Player HUD

Temperature, wetness and insulation are shown on the **scoreboard sidebar**, for example:

```
 Primordial
 Temperature   34°C Hot
 Wetness       Damp 18%
 Insulation    +50°C
```

- In the Overworld, a Season line shows the season and day, for example "Winter, day 3/24".
- The Temperature line shows the felt temperature (the outside after clothing and wetness) and the body's state, which is **red** when Hot and **aqua** when Cold or Freezing. Insulation shows the worn points after wetness, in °C.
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
- **Day length.** Day and night last `day_minutes` and `night_minutes` real minutes (default 10 each, as in vanilla). Seasonal day length (long summer days, long winter nights) scales them; it is a config option, **off by default**, because long dark nights are more annoying than immersive. Sleeping still skips the night.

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

Death works as in vanilla: items and some XP drop where you fell.

**Ironman** is a player's own opt-in (`/primordial ironman`, run twice to confirm, only at level 1 or below). An Ironman has half max health; on death all their items are destroyed (armor and offhand included, whatever keepInventory says) and all their XP is lost, none of it dropped, and their name shows dark red so others can tell. The server hears when one falls. Only an operator can turn it off.

### XP and enchanting

XP, the enchanting table and the anvil work as in vanilla: levels and Lapis. Two anvil exceptions (`world.json`): a repair that adds no enchantments costs no levels and adds no prior-work penalty (`anvil_free_repairs`; a rename on top still costs 1), and costs stop at 39 so the anvil never says "Too expensive!" (`anvil_never_too_expensive`). The enchanting table and villagers offer Primordial enchantments alongside vanilla ones, at their usual ranks; ranks above that come from books dropped by Rare and stronger mobs, chest loot, and combining in an anvil, up to X.

Villagers and wandering traders sell enchantments up to rank III (`trade_rank`), or lower where vanilla's top rank is lower (Fire Aspect II, Mending I). A book's price follows its rank, as in vanilla, and offers reroll as in vanilla.

### Durability and broken items

Items are **never destroyed** by running out of durability. At 0 durability an item becomes **Broken** instead, like vanilla Elytra:

- Its name shows a red **[Broken]** tag and its lore says it must be repaired.
- It gives **no benefits** until repaired above 0: armor gives no armor, toughness or insulation; weapons hit like a bare hand; tools mine like a bare hand; bows and crossbows cannot shoot; and all modifiers are inactive.
- It works normally again as soon as repairs (anvil, crafting grid or Mending) bring durability above 0.

This makes gear something to maintain rather than replace. Nobody loses a perfected Legendary to bad luck, but neglect still has a cost: the item stops working when you need it.

### Enchantment ranks

Every enchantment has ranks I to X. Its effect grows with rank, from the modifier's minimum at I to its maximum at X (`item_modifiers.json`). For vanilla enchantments, rank V works like vanilla's best, lower ranks are weaker and higher ranks stronger.

---

## 15. Reasons to come back

Ideas that give experienced players new goals, roughly in order of value for effort.

1. **Legendary hunts (built).** Rare, named, with a boss bar and a guaranteed prize. Players roam the wild looking for them.
2. **Perfecting gear.** Ranks up to X and ten enchantments per item make "my perfect boots" a long-term project.
3. **Raising a wolf.** Wolf armor takes enchantments, so a wolf grows with the gear you give it (section 22).
4. **Seasonal expeditions.** Some places are only safe in some seasons: deserts in winter, snowy mountains in summer. Players plan trips around the calendar.
5. **Seasonal events (later).** A rare winter-only Legendary, or summer heat waves, once the base systems are stable.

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
| `danger.json` | Settling, spawn area, dimension floors, Rare and stronger mob stats, Legendary rules, which mobs roll a rarity |
| `player.json` | Ironman health, elytra flight, path speed |
| `combat.json` | Elements, resistances, stuns, Thorned and Vampiric caps |
| `rarity.json` | Modifier counts per tier, rarity chances, item rarity thresholds, reward multipliers |
| `item_modifiers.json` | Every item modifier: values, weight, allowed items |
| `mob_modifiers.json` | Every mob modifier: values, weight, allowed mobs |
| `temperature.json` | Temperature model, wetness, Freezing, heat stroke |
| `insulation.json` | Insulation points per wearable item |
| `biomes.json` | Temperature per Overworld biome |
| `seasons.json` | Season length, effects per season, biome variants, snow and melt |
| `loot.json` | Book drops, chest loot, area fatigue |
| `enchanting.json` | Maximum rank and enchantments per item |
| `hud.json` | Whether the sidebar shows by default |
| `world.json` | Harvesting, doors, leaves, griefing, phantoms and other world rules |
| `quests.json` | Quest Book price, limit, scaling, rarity and rewards |
| `quest_pool.json` | The tasks each profession gives |
| `food.json` | Hunger, saturation and Regeneration per food |

**Format: JSON.** Minecraft already ships the Gson library, so there are no extra dependencies, and JSON is easy for both the mod and a web editor to read and write. Each file has a `$schema` line pointing to a JSON Schema generated from the mod's code. Editors such as VS Code then show descriptions, valid ranges and autocomplete as you type.

### Defaults and overrides

Values are resolved in two layers. A later layer wins:

1. **Built-in defaults** in the mod.
2. **Server overrides**: any value written in the system files.

The system files only need to contain the values a server actually changes. A file with just `{ "settle_hours": 20 }` is valid; everything else comes from the defaults. This keeps configs small, and updating the mod brings in new defaults without overwriting the server's choices.

Example `primordial.json`:

```json
{
  "$schema": "./schema/primordial.schema.json",
  "config_version": 1,
  "systems": { "temperature": true, "seasons": true, "danger": true, "loot": true }
}
```

### Loading and checking

- `/primordial reload` reloads config without a restart. Its reply names the changes that only apply after a restart (`enchanting.max_rank`, and an item modifier's `weight`, `ranks` or `rolls_on`, since enchantments are built at start-up).
- Every value is checked against its allowed range when loaded. A bad value logs a clear warning naming the file and key, and falls back to the default instead of crashing the server.
- At start-up the server warns about any modifier or enchantment id the code uses that the config or registry doesn't have.
- `/primordial config` lists every value the server has overridden.
- `config_version` lets future versions of the mod migrate old files automatically.

### Config editor

A small **web page** to edit config without writing JSON.

- **One HTML file** in the repository (`tools/config-editor/index.html`). It opens in any browser, needs no install and no server, and works offline.
- It reads the same JSON Schemas the mod generates, so every setting the mod adds shows up in the editor automatically, with its description, range and unit.
- Changed values are highlighted, with the default shown next to them and a reset button.
- **Tabs per system** (Danger, Player, Temperature...). The modifier tabs show the item and mob compatibility grids as checkboxes, like the spreadsheet.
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
- Items carry Primordial data: rarity and Broken state, and Primordial enchantments.
- Mobs store their rarity and modifiers; player data stores temperature and wetness.
- Snow layers and ice placed by seasons stay where they are.

Because of this, server owners should **back up the world before installing**. The README and the mod's first-start log message say so.

---

## 19. Advancements

Advancements are the main way new players learn Primordial. Each one teaches one thing: its **description says what to do or what the system means**, and completing it shows the usual toast. The first advancements in each tab are easy and happen naturally in the first hours; later ones become goals and challenges for experienced players.

### How it works on vanilla clients

- Advancements are data files inside the mod (`data/primordial/advancement/...`). The server sends them to players, so they show up in the normal advancements screen as **three new tabs**, with no client mod or resource pack.
- Where a vanilla trigger fits (changing dimension, crafting, killing a mob, an item entering the inventory), it is used directly. Everything else (temperature, insulation, season, rarity) uses an `impossible` criterion that the mod grants from code when the condition is met.
- No rewards; the advancement is the reward.

Frames: **task** (normal), **goal** (rounded, a milestone), **challenge** (spiky, purple toast, for veterans). Hidden advancements are marked; they only show once earned.

### Tab 1: Survival (temperature, seasons, gear)

Root: **Primordial: Survival** · "The world has weather now. Dress for it." · granted on first join · icon Campfire · background Snow.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `survival/chilly` | A Chill in the Air | Feel your body temperature drop to Cold. Watch the scoreboard. | Body state Cold or colder | task | root |
| `survival/warm_up` | Warm Hands | Warm up from Cold next to a campfire, furnace or other heat source | Leave Cold while within 5 blocks of a heat source | task | chilly |
| `survival/frozen` | Frostbite | Get the Freezing effect, from cold or from a Freezing mob | Freezing effect applied | task | chilly |
| `survival/warm` | Breaking a Sweat | Feel your body temperature rise to Hot | Body state Hot | task | root |
| `survival/heat_stroke` | Heat Stroke | Overheat until heat stroke blinds you. Shade, water or lighter clothes help | Body at 40 °C or hotter | task | warm |
| `survival/cave_shelter` | Cool Down Below | Shelter underground, where temperature stays mild all year | Go from Hot or Cold to Comfortable while below Y 40 | task | warm |
| `survival/wet` | Caught in the Rain | Get Wet. Wet clothes keep you warm only half as well | Wetness state Wet | task | root |
| `survival/drenched` | Soaked to the Bone | Get Drenched. Now your clothes make you colder | Wetness state Drenched | task | wet |
| `survival/dry_off` | Drip Dry | Dry off from Soaked to Dry | Wetness Soaked → Dry within one life | task | drenched |
| `survival/dressed_warm` | Bundled Up | Wear 40 insulation. Leather insulates; most metal armor doesn't | Effective insulation ≥ 40 | goal | wet |
| `survival/best_dressed` | Dressed for the End of the World | Wear 80 insulation | Effective insulation ≥ 80 | challenge | dressed_warm |
| `survival/season_change` | The Turning Year | Live through a change of season | Online when the season changes | task | root |
| `survival/first_winter` | Winter Is Here | Crops stop growing outside in winter. Hope you stocked up | First day of Winter while online | task | season_change |
| `survival/greenhouse` | Greenhouse | Harvest a fully grown crop in winter. Crops grow under a roof with light and heat | Break a mature crop during Winter | goal | first_winter |
| `survival/full_year` | Full Circle | Be online for all four seasons | Has seen Spring, Summer, Autumn and Winter | challenge | first_winter |
| `survival/broken` | Wear and Tear | Use an item until it Breaks. It isn't gone, but it does nothing until repaired | An item in the player's inventory becomes Broken | task | root |
| `survival/repaired` | Good as New | Repair a Broken item | Repair an item from 0 durability | task | broken |

### Tab 2: Frontier (the wild, mobs, wolves)

Root: **Primordial: Frontier** · "The wild is dangerous until you make it home." · granted on first join · icon Compass · background Stone.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `frontier/nether` | Into the Fire | Enter the Nether. It never fully calms down | `changed_dimension` to the Nether | task | root |
| `frontier/end` | The Far End | Enter the End, the most dangerous place there is | `changed_dimension` to the End | goal | nether |
| `frontier/uncommon_mob` | Something's Different | Kill an Uncommon mob. Its name shows its modifiers | Kill a mob with rarity ≥ Uncommon | task | root |
| `frontier/rare_mob` | Rare Breed | Kill a Rare mob | Kill a Rare mob | task | uncommon_mob |
| `frontier/epic_mob` | Elite Hunter | Kill an Epic mob | Kill an Epic mob | goal | rare_mob |
| `frontier/legendary_mob` | Legend Slayer | Kill a Legendary mob | Kill a Legendary mob | challenge | epic_mob |
| `frontier/freezing_mob` | Cold Shoulder | Survive a hit from a Frostbitten mob. Its attacks chill you | Hit by a mob with the Frostbitten modifier | task | uncommon_mob |
| `frontier/wolf_armor` | Good Dog | Put enchanted armor on your wolf | Tamed wolf wears enchanted wolf armor | task | root |
| `frontier/wolf_epic` | Alpha | Put Epic armor on your wolf | Tamed wolf wears Epic wolf armor | challenge | wolf_armor |
| `frontier/fatigue` | Diminishing Returns | Kill so many mobs in one place that XP falls by half. Move on to find fresh hunting grounds | Area fatigue at the kill location ≥ 50% | task (hidden) | root |

### Tab 3: Treasure (rarity and enchantments)

Root: **Primordial: Treasure** · "Every item has a story." · granted when the player first picks up an Uncommon or better item · icon Enchanted Book · background Amethyst Block.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `treasure/uncommon` | Not So Common | Find an Uncommon item. Its name colour shows its rarity | `inventory_changed` with an Uncommon item | task | root |
| `treasure/rare` | Rare Find | Find a Rare item | Rare item in inventory | task | uncommon |
| `treasure/epic` | Epic Loot | Find an Epic item | Epic item in inventory | goal | rare |
| `treasure/legendary` | The Stuff of Legend | Find a Legendary item | Legendary item in inventory | challenge | epic |
| `treasure/epic_set` | Fully Kitted | Wear four Epic armor pieces at once | All four armor slots Epic or better | challenge | epic |
| `treasure/book` | Spoils | Get an enchanted book from a Rare or stronger mob | A Rare or stronger mob drops a book for the player | task | root |
| `treasure/rank_x` | To the Max | Get an enchantment to rank X | Enchantment at rank X in inventory | goal | book |
| `treasure/ten` | Overloaded | Have ten enchantments on one item | Item with 10 enchantments in inventory | challenge | rank_x |

### Totals

38 advancements: 3 roots, Survival 17, Frontier 10, Treasure 8, so each tab stays readable.

### Note on Best Dressed

80 insulation needs leather (50) plus high-rank Insulated on most pieces (up to +10 per piece, section 8), which makes Dressed for the End of the World a real veteran challenge.

---

## 20. Optional extras

Quality-of-life ideas, parked for now. Revisit after the core systems are built:

- A guide book given on first join, as a reference alongside the advancements (section 19).
- `/primordial info` showing your temperature, wetness, insulation, danger and season in chat.
- A warning in chat or on the action bar when equipped gear is close to Broken.
- Admin commands: set season, set a player's temperature, spawn a mob with a given rarity and modifiers.
- Seasons pause while no players are online.
- A performance check (`/primordial debug`) showing time spent per system each tick.

---

## 21. Open questions

None. The build order is in [devplan.md](devplan.md).

---

## 22. Wolves

Wolves have no levels. A wolf grows through its armor: wolf armor takes enchantments like player armor, from the enchanting table, an anvil, books and loot, and their effects work on the wolf wearing it.

| Enchantment | On the wolf |
|---|---|
| Vital | More max health |
| Reinforced | More armor |
| Tough | More armor toughness |
| Fleet | Moves faster |
| Savage | Stronger bite |
| Vampiric | Heals a share of the damage it deals |
| Protection, Fire, Blast and Projectile Protection | As on player armor |
| Frost, Poison and Wither Protection | Less damage of that element |
| Thorns | Hurts attackers |
| Unbreaking, Mending | As in vanilla |

Vanilla wolf armor has no slot for anything else, so the wolf's armor is the whole progression. The armor's name colour shows its rarity like any other item.

---

## 23. Villager quests

Villagers give quests: actions to do in the world, not items to hand over.

- **Quest Books.** Every villager with a profession sells a Quest Book (a green knowledge book) for 4 emeralds, 2 per restock. The book rolls its task the moment its buyer carries it: a random task of that profession that the buyer's XP level reaches.
- **Lore** is the task and its tracker, then the reward, for example "Cut down zombies 3/11" and "112 XP, 8 Emeralds". The name shows the profession in the quest's rarity color. A done book glows and plays a level-up chime; nothing is written to chat.
- **Turning in.** Right-click a villager of the same profession with a done book in hand. The book is used up for XP and emeralds. Any other villager just opens their trades.
- **Abandoning.** A book only exists in its owner's inventory. Dropping it, putting it in any other slot (chests, ender chests, the crafting grid, anvils), an item frame, armor stand, allay, decorated pot, shelf or chiseled bookshelf deletes it, and so does dying with it. Bundles refuse it.
- **Three books at most**, active and done together. A villager won't sell a fourth.
- Using a Quest Book does nothing: it never unlocks recipes.

### Difficulty and rewards

```
count   = task count × min(2.5, 1 + 0.03 × XP level) × rarity count     (tasks marked fixed skip the level part)
XP      = the XP of the buyer's next level × rarity reward × task reward
emeralds = 4 × rarity reward × task reward
```

| Rarity | Chance | Count | Reward |
|---|---:|---:|---:|
| Common | 60% | ×1 | ×1 |
| Uncommon | 25% | ×1.5 | ×2 |
| Rare | 12% | ×2 | ×3.5 |
| Epic | 3% | ×3 | ×6 |

A Common quest is worth a level, an Epic one about six. Rerolling for an Epic by dropping books costs about 130 emeralds on average, more than it pays.

### Tasks

Defaults, from the Quests sheet (`quest_pool.json`). "From" is the XP level a task needs; harder tasks open up as players level.

| Profession | Task | Type | Counts | From | Count | Reward |
|---|---|---|---|---:|---:|---:|
| Armorer | Smelt down iron helmets | `smelt` | iron helmet | 0 | 2 | ×1 |
| Armorer | Smelt down chainmail armor | `smelt` | chainmail helmet, chainmail chestplate, chainmail leggings, chainmail boots | 5 | 2 | ×1.2 |
| Armorer | Smelt down golden helmets | `smelt` | golden helmet | 10 | 2 | ×1.2 |
| Armorer | Smelt down iron chestplates | `smelt` | iron chestplate | 15 | 1 | ×1.5 |
| Armorer | Build an iron golem | `summon` | iron golem | 10 | 1 (fixed) | ×2 |
| Butcher | Slaughter chickens | `kill` | chicken | 0 | 5 | ×1 |
| Butcher | Slaughter pigs | `kill` | pig | 0 | 5 | ×1 |
| Butcher | Slaughter cows | `kill` | cow | 0 | 5 | ×1 |
| Butcher | Hunt rabbits | `kill` | rabbit | 5 | 3 | ×1.3 |
| Butcher | Hunt hoglins | `kill` | hoglin | 20 | 3 | ×2 |
| Cartographer | Map a desert | `map` | desert | 0 | 1 (fixed) | ×1 |
| Cartographer | Map a jungle | `map` | jungle, sparse jungle, bamboo jungle | 5 | 1 (fixed) | ×1.3 |
| Cartographer | Map a cherry grove | `map` | cherry grove | 10 | 1 (fixed) | ×1.5 |
| Cartographer | Map the badlands | `map` | badlands, eroded badlands, wooded badlands | 10 | 1 (fixed) | ×1.5 |
| Cartographer | Map the ice spikes | `map` | ice spikes | 15 | 1 (fixed) | ×2 |
| Cartographer | Map a mushroom island | `map` | mushroom fields | 20 | 1 (fixed) | ×2.5 |
| Cartographer | Map the deep dark | `map` | deep dark | 25 | 1 (fixed) | ×3 |
| Cleric | Splash zombies with Healing | `splash` | instant health → zombie | 0 | 3 | ×1 |
| Cleric | Splash spiders with Slowness | `splash` | slowness → spider | 5 | 3 | ×1.2 |
| Cleric | Splash skeletons with Weakness | `splash` | weakness → skeleton | 10 | 3 | ×1.3 |
| Cleric | Brew Strength potions | `brew` | strength | 5 | 3 | ×1 |
| Cleric | Cure a zombie villager | `cure` | zombie villager | 15 | 1 (fixed) | ×3 |
| Farmer | Harvest wheat | `break` | wheat | 0 | 16 | ×1 |
| Farmer | Harvest carrots | `break` | carrots | 0 | 16 | ×1 |
| Farmer | Harvest potatoes | `break` | potatoes | 0 | 16 | ×1 |
| Farmer | Harvest beetroots | `break` | beetroots | 5 | 16 | ×1 |
| Farmer | Harvest melons | `break` | melon | 5 | 8 | ×1 |
| Farmer | Harvest cocoa | `break` | cocoa | 10 | 8 | ×1.2 |
| Fisherman | Catch cod | `fish` | cod | 0 | 5 | ×1 |
| Fisherman | Catch salmon | `fish` | salmon | 0 | 5 | ×1 |
| Fisherman | Catch tropical fish | `fish` | tropical fish | 5 | 3 | ×1.5 |
| Fisherman | Catch pufferfish | `fish` | pufferfish | 10 | 3 | ×1.5 |
| Fisherman | Catch an axolotl in a bucket | `bucket` | axolotl bucket | 15 | 1 (fixed) | ×2.5 |
| Fletcher | Shoot down skeletons | `kill_bow` | skeleton, stray, bogged | 0 | 5 | ×1 |
| Fletcher | Shoot down zombies | `kill_bow` | zombie, husk, drowned | 0 | 5 | ×1 |
| Fletcher | Shoot down spiders | `kill_bow` | spider, cave spider | 5 | 5 | ×1.1 |
| Fletcher | Shoot down creepers | `kill_bow` | creeper | 5 | 3 | ×1.3 |
| Fletcher | Shoot down phantoms | `kill_bow` | phantom | 15 | 3 | ×2 |
| Fletcher | Shoot down blazes | `kill_bow` | blaze | 20 | 4 | ×2.5 |
| Leatherworker | Breed cows | `breed` | cow | 0 | 3 | ×1 |
| Leatherworker | Breed horses | `breed` | horse, donkey | 5 | 2 | ×1.3 |
| Leatherworker | Tame a horse | `tame` | horse, donkey, mule | 5 | 1 (fixed) | ×1.5 |
| Leatherworker | Breed llamas | `breed` | llama | 10 | 2 | ×1.3 |
| Leatherworker | Breed rabbits | `breed` | rabbit | 10 | 2 | ×1.3 |
| Librarian | Enchant at an enchanting table | `enchant` | * | 0 | 2 | ×1 |
| Librarian | Enchant books | `enchant` | book | 0 | 2 | ×1 |
| Librarian | Enchant at a level 30 offer | `enchant` | * (30+ levels) | 30 | 2 | ×1.5 |
| Mason | Mine stone | `break` | stone | 0 | 64 | ×1 |
| Mason | Mine deepslate | `break` | deepslate | 5 | 64 | ×1.2 |
| Mason | Slay silverfish | `kill` | silverfish | 10 | 5 | ×1.5 |
| Shepherd | Shear white sheep | `shear` | white | 0 | 5 | ×1 |
| Shepherd | Breed sheep | `breed` | sheep | 0 | 3 | ×1 |
| Shepherd | Shear black sheep | `shear` | black | 5 | 2 | ×1.3 |
| Shepherd | Shear brown sheep | `shear` | brown | 10 | 2 | ×1.5 |
| Shepherd | Shear a pink sheep | `shear` | pink | 20 | 1 (fixed) | ×2.5 |
| Toolsmith | Mine coal ore | `break` | coal ore, deepslate coal ore | 0 | 16 | ×1 |
| Toolsmith | Mine copper ore | `break` | copper ore, deepslate copper ore | 0 | 16 | ×1 |
| Toolsmith | Mine iron ore | `break` | iron ore, deepslate iron ore | 5 | 12 | ×1.2 |
| Toolsmith | Mine gold ore | `break` | gold ore, deepslate gold ore, nether gold ore | 10 | 8 | ×1.5 |
| Toolsmith | Mine redstone ore | `break` | redstone ore, deepslate redstone ore | 10 | 8 | ×1.3 |
| Toolsmith | Mine lapis ore | `break` | lapis ore, deepslate lapis ore | 15 | 6 | ×1.5 |
| Toolsmith | Mine diamond ore | `break` | diamond ore, deepslate diamond ore | 20 | 4 | ×2.5 |
| Toolsmith | Mine emerald ore | `break` | emerald ore, deepslate emerald ore | 25 | 1 (fixed) | ×3 |
| Weaponsmith | Cut down zombies | `kill_melee` | zombie, husk, drowned, zombie villager | 0 | 8 | ×1 |
| Weaponsmith | Cut down spiders | `kill_melee` | spider, cave spider | 0 | 6 | ×1 |
| Weaponsmith | Cut down endermen | `kill_melee` | enderman | 10 | 3 | ×1.5 |
| Weaponsmith | Cut down blazes | `kill_melee` | blaze | 15 | 4 | ×2 |
| Weaponsmith | Cut down wither skeletons | `kill_melee` | wither skeleton | 20 | 3 | ×2.5 |
| Weaponsmith | Cut down piglin brutes | `kill_melee` | piglin brute | 25 | 2 | ×3 |

How each type counts:

| Type | Counts when |
|---|---|
| `kill`, `kill_bow`, `kill_melee` | The player kills the mob: any way, with an arrow, or in melee |
| `splash` | The player's splash potion with the effect reaches the mob |
| `map` | The player uses an empty map in the biome |
| `fish` | The player fishes up the item |
| `smelt` | A furnace smelts the item, credited to the player who takes the output |
| `break` | The player breaks the block without Silk Touch; crops only count fully grown |
| `breed`, `tame`, `summon`, `cure` | The player breeds or tames the animal, builds the golem, or cures a zombie villager |
| `brew` | The player takes a potion with the effect out of a brewing stand |
| `enchant` | The player enchants the item at a table, at an offer of at least "with" levels |
| `bucket` | The player catches the mob in a bucket |
| `shear` | The player shears a sheep of the color |

Silk Touch never counts, so ores and stone can't be placed and mined again. Blocks that drop themselves without Silk Touch (logs, sand, netherrack) are left out of the pool for the same reason.

---

## 24. Food

Effort feeds more. Food that farms itself (chicken cookers, kelp, melons, honey, golden carrots from gold farms) gives less; dishes that take several farms and fill a slot each (stews, pie, cake) give more and add a few seconds of Regeneration. Values come from the Food sheet (`food.json`) and apply on the server, so vanilla clients eat as usual. Foods not listed keep vanilla values.

| Food | Vanilla (hunger / saturation) | Primordial | Regeneration (s) | Why |
|---|---|---|---:|---|
| Apple | 4 / 2.4 | 4 / 2.4 |  | From leaves; hard to farm |
| Baked potato | 5 / 6 | 4 / 3 |  | Auto potato farm and smelter; stacks to 64 |
| Beetroot | 1 / 1.2 | 1 / 1.2 |  | Raw crop |
| Beetroot soup | 6 / 7.2 | 8 / 10 | 5 | Six beetroots and a bowl; one per slot |
| Bread | 5 / 6 | 4 / 4 |  | Villager wheat farms; one craft |
| Cake | 2 / 0.4 | 3 / 3 | 3 | Per slice. Milk, sugar, eggs and wheat; placed as a block |
| Carrot | 3 / 3.6 | 2 / 1.2 |  | Raw crop; villager farms |
| Chorus fruit | 4 / 2.4 | 4 / 2.4 |  | End only; teleports you |
| Cooked beef | 8 / 12.8 | 7 / 9 |  | Breed and cook; the old best food |
| Cooked chicken | 6 / 7.2 | 4 / 3 |  | Chicken cookers run on their own |
| Cooked cod | 5 / 6 | 5 / 6 |  | Fishing |
| Cooked mutton | 6 / 9.6 | 6 / 7.2 |  | Breed and cook |
| Cooked porkchop | 8 / 12.8 | 7 / 9 |  | Breed and cook; the old best food |
| Cooked rabbit | 5 / 6 | 6 / 8 |  | Rabbits are hard to farm |
| Cooked salmon | 6 / 9.6 | 6 / 8 |  | Fishing |
| Cookie | 2 / 0.4 | 2 / 1 |  | Cocoa and wheat; eight per craft |
| Dried kelp | 1 / 0.6 | 1 / 0.6 |  | Fully automatic |
| Golden carrot | 6 / 14.4 | 5 / 6 |  | Gold farms and carrot farms make it cheap; was the best food |
| Honey bottle | 6 / 1.2 | 4 / 1.2 |  | Honey farms run on their own |
| Melon slice | 2 / 1.2 | 1 / 0.6 |  | Fully automatic |
| Mushroom stew | 6 / 7.2 | 7 / 8 | 3 | Mooshrooms give it for a bowl |
| Pumpkin pie | 8 / 4.8 | 8 / 8 | 5 | Pumpkin, sugar and egg: three farms |
| Rabbit stew | 10 / 12 | 14 / 18 | 10 | Rabbit, carrot, baked potato, mushroom and a bowl; one per slot |
| Rotten flesh | 4 / 0.8 | 2 / 0.4 |  | Zombie farms drop stacks |
| Sweet berries | 2 / 0.4 | 1 / 0.4 |  | Auto-harvested |
