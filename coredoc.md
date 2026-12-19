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

Items and mobs share five rarity tiers. The first four reuse Minecraft's own rarity names and colors; Legendary is gold.

| Rarity    | Color        | Mob modifiers | Item: sum of enchantment ranks |
|-----------|--------------|--------------:|-------------------------------:|
| Common    | White        | 0             | 0                              |
| Uncommon  | Yellow       | 1–2           | 1–9                            |
| Rare      | Aqua         | 3–4           | 10–19                          |
| Epic      | Light purple | exactly 5     | 20–34                          |
| Legendary | Gold         | 6             | 35 or more                     |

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

- "Zombie" uses the mob's rarity color; the modifier list is gray.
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

Insulation and wetness are part of one temperature simulation. The temperature system decides the environmental temperature; insulation and wetness decide how quickly the player's body temperature follows it.

### Temperature model

Temperature uses one scale for both the environment and the player's body: **−100 (lethal cold) to +100 (lethal heat), with 0 comfortable**.

**Environment temperature** is the sum of:

| Factor | Effect |
|---|---|
| Biome | From the biome table (`biomes.json`, below). Biomes not in it (modded ones) follow vanilla's base temperature: snowy −40, plains 0, desert +35. Nether +45, End −50 |
| Season | Winter −25, autumn and spring −5, summer +15 (section 13) |
| Time of day | Night −10 on the surface; deserts −25 at night |
| Weather | Rain −10, snow −15, thunderstorm −15 |
| Altitude | −1 per 8 blocks above Y 100 |
| Underground | Below Y 40 with no sky, temperature moves halfway toward 0. Caves are shelter from both cold and heat |
| Heat sources | Campfire, fire, furnace, lava or magma within 5 blocks: up to +30, stronger the closer you are |
| Water | Standing in water −40, and wetness rises |

**Body temperature** heads for a target set by the environment and what you wear, closing 5% of the gap every second (cooling is slowed by insulation as well):

```
warmth = insulation % × wetness multiplier        (gear with positive points)
shield = −insulation %                            (gear with negative points)

cold (environment < 0):  target = environment × (1 − warmth)
heat (environment ≥ 0):  target = environment × (1 − shield) + 60 × warmth
change per second        = (target − body) × 5% × (1 − warmth while cooling)
```

- Warm clothing keeps its share of the cold out, so leather holds a winter night at Chilly instead of Freezing.
- In heat it works against you: warm clothing traps heat (`env_insulation_heat`, 60 × warmth). Leather, iron or diamond in a summer desert cause heat stroke. Players change clothes for the climate, which is the main reason insulation and armor are separate.
- **Heat shielding.** Chainmail, gold and netherite have negative points. Their share keeps heat out (desert sun, the Nether, lava nearby) but does nothing against cold. Netherite lets you stand next to lava; in it, you still burn.
- Wetness only weakens warmth; a heat shield works wet or dry.

**Biome table** (`biomes.json`, the Biomes sheet), before season, time of day and weather. Rare cold biomes are colder than common ones, and warm biomes are graded:

| Temperature | Biomes |
|---:|---|
| −60 | Ice Spikes, Frozen Peaks |
| −55 | Jagged Peaks, Deep Frozen Ocean |
| −50 | Ice Caves, Frozen Ocean, Snowy Slopes |
| −45 | Snowy Taiga, Frozen River |
| −40 | Snowy Plains |
| −35 | Grove, Snowy Beach |
| −20 | Taigas, Windswept Hills, Windswept Gravelly Hills, Deep Cold Ocean |
| −15 | Windswept Forest, Stony Shore, Cold Ocean |
| −10 | Stony Peaks, Pale Garden, Meadow |
| −5 | Cherry Grove, Birch Forests, Dappled Forest, Deep Ocean, River |
| 0 | Plains, Sunflower Plains, Forest, Flower Forest, Dark Forest, Ocean, Mushroom Fields, Deep Dark, Dripstone Caves |
| 5 | Beach, Deep Lukewarm Ocean |
| 10 | Lukewarm Ocean, Swamp, Lush Caves, Sulfur Caves |
| 15 | Warm Ocean, Mangrove Swamp, Sparse Jungle |
| 20 | Savanna Plateau, Windswept Savanna |
| 22 | Savanna, Jungle, Bamboo Jungle |
| 35 | Desert, Wooded Badlands |
| 40 | Badlands, Eroded Badlands |

| Body temperature | State | Effect |
|---:|---|---|
| −100 to −70 | Freezing | Freezing effect; cold damage |
| −70 to −40 | Cold | Slower movement and mining |
| −40 to −15 | Chilly | Hunger drains faster |
| −15 to 15 | Comfortable | None |
| 15 to 40 | Warm | Thirstier: hunger drains faster |
| 40 to 70 | Hot | Slower attack speed; Temperature text turns gold |
| 70 to 100 | Heat stroke | Blindness, then heat stroke damage (section 10); text turns red |

### Insulation points

Each wearable piece gives a whole number of **insulation points**, negative for heat-shielding metals. The player's points are added up and turned into an insulation percentage:

```
insulation % = 100 × points / (|points| + K)        (default K = 10)
```

This has diminishing returns: more gear always helps, but 100% is never reached. Defaults (editable in the Insulation sheet):

| Set | Head / Chest / Legs / Feet | Points | Insulation | Role |
|---|---|---:|---:|---|
| Leather | 3 / 5 / 4 / 2 | 14 | 58% (Medium) | Best for the cold; heat stroke in the desert |
| Copper | 1 / 2 / 2 / 1 | 6 | 38% (Low) | Some warmth |
| Iron | 2 / 2 / 2 / 1 | 7 | 41% (Medium) | Short trips in the cold |
| Diamond | 2 / 2 / 2 / 2 | 8 | 44% (Medium) | Short trips in the cold |
| Chainmail | −1 / −1 / −1 / −1 | −4 | −29% (heat shield) | Breathable: fine in the desert |
| Gold | −1 / −2 / −2 / −1 | −6 | −38% (heat shield) | The Nether and the desert |
| Netherite | −3 / −4 / −4 / −3 | −14 | −58% (heat shield) | Stand next to lava |

Turtle Shell gives 2 and Elytra gives 1. The Insulated enchantment adds +1 to +10 points per piece, by rank, so only rank X reaches +10. Leather with four +10 pieces gives 54 points (84%), the only way to reach Best. Each piece's lore shows its total, for example "+5 Insulation"; heat-shielding pieces, and Breathable or Permeable ones, show negative points in red. Breathable and Permeable turn any piece toward a heat shield.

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

- High insulation protects against cold; low insulation gives limited protection.
- Wet equipment becomes less effective, and Drenched equipment speeds up heat loss.
- Heat sources help players recover from cold.
- Specialized equipment makes otherwise deadly regions survivable.

Where a full set settles, and seconds from a comfortable body to that state (default config, standing still, dry, no Insulated or Breathable enchantments; "next to lava" is the full +30 heat source):

| Place | Env | None | Leather | Chainmail | Copper | Iron | Gold | Diamond | Netherite |
|---|---:|---|---|---|---|---|---|---|---|
| Desert, summer day | 50 | Hot 32s | Heat stroke 34s | Warm 11s | Heat stroke 66s | Heat stroke 54s | Warm 13s | Heat stroke 48s | Warm 25s |
| Desert, spring day | 30 | Warm 14s | Hot 19s | Warm 24s | Hot 28s | Hot 26s | Warm 32s | Hot 24s | Comfortable |
| Jungle, summer day | 37 | Warm 11s | Heat stroke 70s | Warm 17s | Hot 22s | Hot 21s | Warm 21s | Hot 20s | Warm 71s |
| Badlands, summer day | 55 | Hot 26s | Heat stroke 30s | Warm 10s | Heat stroke 46s | Heat stroke 42s | Warm 12s | Heat stroke 38s | Warm 21s |
| Nether | 45 | Hot 43s | Heat stroke 41s | Warm 13s | Hot 18s | Hot 17s | Warm 15s | Heat stroke 74s | Warm 32s |
| Nether, next to lava | 75 | Heat stroke 53s | Heat stroke 20s | Hot 27s | Heat stroke 25s | Heat stroke 24s | Hot 38s | Heat stroke 23s | Warm 13s |
| Snowy plains, winter night | −75 | Freezing 53s | Chilly 32s | Freezing 53s | Cold 61s | Cold 80s | Freezing 53s | Cold 115s | Freezing 53s |
| Ice spikes, winter day | −85 | Freezing 34s | Chilly 27s | Freezing 34s | Cold 45s | Cold 54s | Freezing 34s | Cold 67s | Freezing 34s |
| Ice spikes, winter night | −95 | Freezing 27s | Chilly 23s | Freezing 27s | Cold 36s | Cold 43s | Freezing 27s | Cold 51s | Freezing 27s |
| Frozen peaks, winter night (Y 200) | −107.5 | Freezing 21s | Cold 107s | Freezing 21s | Cold 29s | Cold 34s | Freezing 21s | Cold 40s | Freezing 21s |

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

Temperature, wetness and insulation are shown on the **scoreboard sidebar**, for example:

```
 Primordial
 Temperature   Hot
 Wetness       Damp 18%
 Insulation    46%
```

- In the Overworld, a Season line shows the season and day, for example "Winter, day 3/24".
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

### Note on Best insulation

Best insulation (80%) needs 40 points. It is reachable only with high-rank Insulated leather (up to +10 per piece, section 8), which makes Dressed for the End of the World a real veteran challenge.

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
