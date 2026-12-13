# Primordial: Core Design Document

Primordial is a server-side Fabric mod that adds RPG-style rarity, regional mob scaling and a survival temperature system. Everything runs on the server and works with unmodded vanilla clients.

## Contents

1. [Design principles](#1-design-principles)
2. [Rarity](#2-rarity)
3. [Item modifiers](#3-item-modifiers)
4. [Mob modifiers](#4-mob-modifiers)
5. [Regional mob level scaling](#5-regional-mob-level-scaling)
6. [Temperature, insulation and wetness](#6-temperature-insulation-and-wetness)
7. [Freezing](#7-freezing)
8. [Temperature status effects](#8-temperature-status-effects)
9. [Temperature damage](#9-temperature-damage)
10. [Open questions](#10-open-questions)

The full modifier list, with which items and mobs each modifier can roll on, lives in [`modifiers.xlsx`](modifiers.xlsx).

---

## 1. Design principles

- Common, Uncommon, Rare and Epic are shared rarity tiers for items and hostile mobs.
- Rarity decides how many modifiers something has, not how strong each one is.
- Mob level scales with three-dimensional distance from the world origin.
- Mob level raises base health, attack damage and the chance of modifiers.
- Mob level is generated at spawn and persists.
- Equipment uses one unified **insulation** attribute. There are no separate cold or heat resistance values or modifiers.
- Wetness reduces insulation, and can push it negative.
- Armor is not automatically the best survival clothing. Equipment should trade combat strength against environmental protection.
- Every value, threshold and probability is configurable.
- All systems are server-authoritative and compatible with vanilla clients.

---

## 2. Rarity

Items and hostile mobs share four rarity tiers. They reuse Minecraft's own rarity names and colors.

| Rarity   | Color (vanilla) | Modifiers | Meaning                                         |
|----------|-----------------|----------:|-------------------------------------------------|
| Common   | White           | 0         | No modifiers                                    |
| Uncommon | Yellow          | 1–2       | Basic modified equipment or enemies             |
| Rare     | Aqua            | 3–4       | Strong combinations of modifiers                |
| Epic     | Light purple    | 5         | Highly modified equipment or dangerous enemies  |

A single item or mob never rolls the same modifier twice, so every item type and mob type needs at least five compatible modifiers to be able to roll Epic.

---

## 3. Item modifiers

Items can generate with random modifiers according to their rarity. Each modifier is only allowed on the item types it makes sense for: for example, movement speed only rolls on boots.

Modifier categories:

- **Combat:** attack damage, attack speed, knockback, reach.
- **Defense:** maximum health, armor, armor toughness, knockback resistance.
- **Movement:** movement speed, jump strength, safe fall distance, step height.
- **Environmental:** insulation, wetness resistance, drying speed. Insulation replaces cold and heat resistance, so those are not modifiers.
- **Utility:** mining speed, durability, luck, breathing.
- **Special abilities:** on-hit effects such as lifesteal, freezing or setting the target on fire.

Where a vanilla attribute exists (for example `movement_speed` or `armor`), the modifier should be an attribute modifier on the item, so vanilla clients show it in the tooltip. Custom effects need server-side logic and should be described in the item's lore.

---

## 4. Mob modifiers

Hostile mobs can spawn with random modifiers according to their rarity. Modifiers are picked from configurable pools, and each modifier is only allowed on mobs it makes sense for (a ranged-only modifier never rolls on a zombie, and Sunproof only rolls on undead that burn in daylight).

### Nameplates

A modified mob shows its level, name and modifiers on one line, using the mob's normal custom name:

> **Level 40 Zombie** (Hasted, Regenerating, Vampiric)

- "Level 40 Zombie" uses the mob's rarity color; the modifier list is gray.
- The modifier names shown must match the modifiers actually applied.
- A vanilla nameplate can only show one line. A second line would need an extra text-display entity riding every mob, so it is not used.

---

## 5. Regional mob level scaling

Mob level is based on how far the spawn point is from the world origin `(0, 0, 0)`, using three-dimensional distance:

```
distance = sqrt(x² + y² + z²)
```

The further from the origin, the higher the level of naturally spawned hostile mobs.

### Level curve

| Setting | Default |
|---|---:|
| Level at the origin | 1 |
| Maximum level | 80 |
| Distance for maximum level | 15,000 blocks |

```
level = clamp(1 + 79 × distance / 15000, 1, 80)
```

That is roughly one level every 190 blocks. Depth counts the same as horizontal distance, but the world is only 384 blocks tall, so Y adds at most about two levels.

### What level changes

Higher-level mobs get:

- Higher base maximum health.
- Higher attack damage.
- A higher chance to roll modifiers, and to roll higher rarities.

Level scaling is applied to base attributes **before** any modifiers.

### Rarity chance by level

- Low-level mobs are mostly Common.
- Higher-level mobs are increasingly Uncommon.
- Rare mobs become more common in dangerous regions.
- Epic mobs are exceptionally dangerous encounters.

The rarity probabilities are configurable.

### When level is decided

Level is decided once, from the mob's spawn position, and stored on the mob. This means:

- Mobs keep their level when players move away.
- Luring a mob into a more dangerous region does not make it stronger.
- Existing mobs keep their generated stats.
- Levels survive server restarts.
- Several nearby players never cause a mob's level to change.

---

## 6. Temperature, insulation and wetness

Insulation and wetness are part of one temperature simulation. The temperature system decides the environmental temperature; insulation and wetness decide how quickly the player's body temperature follows it.

### Insulation

Insulation is a percentage provided by worn equipment. Each wearable piece has a configurable insulation value, and the player's total is combined from their gear by a configurable method.

| Insulation | Quality |
|-----------:|---------|
| 0–20%      | Worst   |
| 20–40%     | Low     |
| 40–60%     | Medium  |
| 60–80%     | High    |
| 80–100%    | Best    |

### Wetness

Wetness is a separate player value for accumulated moisture. It increases from:

- Rain.
- Swimming.
- Contact with water.
- Powder snow.
- Other configurable conditions.

Wetness multiplies insulation:

| Wetness  | State    | Insulation multiplier |
|---------:|----------|----------------------:|
| 0–5%     | Dry      | 100%                  |
| 5–25%    | Damp     | 80%                   |
| 25–50%   | Wet      | 50%                   |
| 50–80%   | Soaked   | 10%                   |
| 80–100%  | Drenched | −15%                  |

```
effective insulation = equipment insulation × wetness multiplier
```

Example: a player with 80% insulation who is Wet has `80% × 0.50 = 40%` effective insulation.

A Drenched player has negative insulation, so they lose heat faster than an unprotected player.

### Drying

Wetness decreases through:

- Natural drying over time.
- Standing near heat sources.
- Shelter.
- Dry weather.
- Other configurable drying effects.

Drying speed depends on the surrounding conditions.

### How it plays out

- High insulation protects against cold.
- Low insulation gives limited protection.
- Wet equipment becomes less effective.
- Drenched equipment speeds up heat loss.
- Heat sources help players recover from cold.
- Specialized equipment makes otherwise deadly regions survivable.

---

## 7. Freezing

Primordial uses the vanilla **Freezing** status effect (`minecraft:freezing`, added in 26.4; see the [wiki](https://minecraft.wiki/w/Freezing)). In vanilla it works as if the entity were in powder snow: movement slows to half over 7 seconds, then it takes freeze damage every 2 seconds. Leather armor nullifies it, being on fire counters it, and undead mobs are immune. Blazes, magma cubes and striders take extra damage from it.

- **Insulation decides Freezing, not leather.** Primordial removes the vanilla rule that any leather armor piece cancels the effect. Instead, effective insulation (after wetness) reduces how long Freezing lasts and how quickly it builds, by a configurable amount. Leather armor still matters through its insulation value.
- The **Freezing** mob modifier makes a mob's attacks apply the Freezing effect, with configurable chance, duration and cooldown.
- A Freezing hit also immediately lowers the victim's body temperature, so the attack actually chills the player rather than only applying a debuff.
- Low environmental temperature can build up freezing exposure on its own and eventually apply the Freezing effect.
- While Freezing is active, cold exposure is worse: slower movement, impaired actions where appropriate, and higher risk of cold damage.
- Having the Freezing effect does not mean the player is at the most dangerous temperature. Its duration and severity are configurable.

### Avoiding a feedback loop

The Freezing effect affects temperature and temperature affects Freezing. To keep this from running away:

1. A Freezing attack causes an immediate temperature drop and applies the Freezing effect.
2. While the effect is active, it increases ongoing heat loss or slows recovery.
3. The temperature system alone decides whether the player reaches damaging cold thresholds.

---

## 8. Temperature status effects

### Cold exposure

1. Environmental cold, wetness and Freezing attacks lower body temperature.
2. As temperature falls past configured thresholds, the player gets escalating cold penalties.
3. At a critical temperature, the player gets the Freezing effect.
4. At dangerously low temperatures, the temperature system deals periodic damage.

### Heat exposure

1. Hot climates, weather, nearby heat sources and high insulation increase heat exposure.
2. At high temperatures, the player gets a blinding effect to simulate heat stroke.
3. At dangerously high temperatures, the temperature system deals periodic damage.
4. Both effects get more severe and more frequent as temperature rises.

---

## 9. Temperature damage

One controller handles all environmental temperature damage, so two systems never punish the same exposure.

- If the player is burning or in lava, vanilla fire and lava damage take priority, and overheat damage is suppressed.
- Temperature still rises normally while burning, and heat-related visual and movement penalties still apply.
- Once the player stops burning or leaves lava, overheat damage resumes if they are still critically hot.
- The same rule applies to cold: while the player is taking vanilla freeze damage (the Freezing effect or powder snow), cold tick damage is suppressed.

---

## 10. Open questions

These are not decided yet.

1. **Heat stroke effect.** Vanilla has Blindness, Darkness and Nausea. Which one (or which combination by severity)?
2. **Health and damage per level.** Linear or percentage scaling, and is there a cap?
3. **Which mobs get levels.** Hostile only, or neutral mobs (Enderman, Zombified Piglin, Spider) too? Are bosses excluded?
4. **Where modified items come from.** Mob drops, chest loot, crafting, fishing, villager trades? Do higher-level mobs drop higher-rarity items?
5. **Insulation aggregation.** Sum of pieces capped at 100%, or weighted by slot (for example chest 35%, legs 25%, head 20%, feet 20%)?
6. **Player feedback.** How does a vanilla client see temperature and wetness: action bar, boss bar, or scoreboard?
7. **Epic modifier count.** Exactly 5, or 5 and above?
