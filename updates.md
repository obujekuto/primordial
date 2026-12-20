# Primordial: pending updates

Changes agreed in modifiers.xlsx that the code doesn't have yet. Nothing here is built. Work through it once Aleksi says
the sheet is final, then run `tools/export_defaults.py` and delete each item as it lands.

Items marked **Decide** need Aleksi's answer first. Everything else is agreed.

---

## 1. Pillager patrols (Patrols sheet)

- Patrols can bring every illager: Pillager, Vindicator, Evoker, Illusioner, Ravager. Size stays vanilla and the captain
  is always a Pillager with the Ominous Banner.
- Each member after the captain is drawn by weight from the mobs allowed at the patrol's danger and size. A mob at its
  max is skipped.
- Caps: 1 Ravager, 1 spellcaster (Evoker or Illusioner), 2 heavy members (Evoker, Illusioner, Ravager) per patrol.
- Gates: Evoker and Ravager from danger 50%, Illusioner from 75%. Ravager only in patrols of 4 or more. Settled
  chunks get Pillagers and Vindicators only.
- A Ravager is ridden by a Pillager or Vindicator from the same patrol.
- Members roll rarity like other natural spawns, under the region cap.
- **Decide:** patrol Evokers drop a Totem of Undying 25% of the time (vanilla 100%). Raid Evokers stay vanilla.
- Code: new `patrols.json` exported from the Patrols sheet (rules table plus the composition table), and a mixin on
  the patrol spawner (`PatrolSpawner`) that picks members. The Illusioner column on Mob modifiers already exports.

## 2. The Killer Bunny

- A rabbit spawning naturally becomes The Killer Bunny (rabbit variant `evil`) with a 1% chance
  (`killer_bunny_chance`), only where danger is at least 25% (`killer_bunny_min_danger`). New World settings, rows
  120–122.
- It rolls modifiers like a Wolf: the new "Killer Bunny" column on Mob modifiers.
- Code: hook rabbit natural spawns. The modifier exporter will write the id `killer_bunny`, which isn't an entity type,
  so the mob modifier code must map it to a rabbit with the evil variant (or the exporter writes it as a special key).
- Quest `butcher_killer_bunny` (kill rabbit, With `killer`).

## 3. Quests (Quests and Quest types sheets)

The table was streamlined. Colour and variant quests became one row that picks a target at random (for example one
"Shear {target} sheep" row with all 16 colours instead of five colour rows), and new quests were added. 113 tasks.

### 3.1 Picks and grouped targets

- New column K, **Picks**: how many targets one Quest Book asks for, chosen when the book is made. Blank = any target
  counts, as today. Every row with Picks uses 1.
- Targets: `|` separates choices, `+` joins ids that count as one choice (`jungle+sparse_jungle+bamboo_jungle` is
  one "jungle" choice).
- `{target}` in the lore text becomes the picked choice's display name: the first id's item, entity, biome or
  structure name, plural where the count is above 1. Sheep colours use the dye colour name.
- Code: the Quest Book stores its picked choice. Exporter: write `picks` and split choices on `|` and ids on `+`
  (currently `+` ends up inside one id). Columns L (Code) and M (Notes) are sheet-only.

### 3.2 New quest types (column L says "New type")

| Type | Counts |
|---|---|
| visit | Entering a structure or dimension (`the_nether`, `the_end`) |
| raid | Raids won |
| block | Attacks blocked with a raised shield (`*` or projectile ids) |
| destroy | Entities destroyed; With `natural` = End pillar crystals only |
| activate | Respawn anchor charged |
| use | Item used on a block (bone meal on a crop or sapling) |
| place | Blocks placed (ids or tags) |
| feed | Mobs fed (dolphin) |
| swim_distance / ride_distance / travel_distance | Blocks swum, ridden or walked |
| reach_y | Reaching a Y level (target = the Y) |
| kill_bow_distance | Bow kill from at least With blocks |
| hit_target | Target block bullseye |
| brush | Suspicious sand or gravel brushed to the end |
| open | Trial vaults opened |
| trial | Trial spawner waves cleared |
| critical_hit | Critical hits, vanilla or Keen |
| trade | Villager trades finished |
| repair | Items repaired at an anvil (ids or tags) |
| trim | Armor trims applied at a smithing table |
| smith | Smithing upgrades made (netherite) |
| compost | Items put in a composter |
| craft | Items crafted (ids or tags) |
| dye | Leather armor dyed, or dye used on a sheep |
| loom | Banner patterns made at a loom |
| stonecut | Items taken from a stonecutter |
| endure | Seconds with the body Comfortable while the environment is at or below −10 °C (With `cold`) or at or above 32 °C (With `hot`) |

### 3.3 New With conditions (column L says "New with")

- `killer`: the rabbit is The Killer Bunny.
- `rare`, `epic`, `legendary`: the mob is that rarity or stronger.
- `winter`: counts only while the season is winter (crops in a greenhouse, ice fishing).
- `raining`: it's raining where the player (or the bobber) is.
- `cold`, `hot`: for `endure`.

### 3.4 Special quests

- Rows with Profession `any`: Warden, Wither, Ender Dragon and a Legendary mob.
- **Decide:** any villager has a 2% chance to offer one in place of its own tasks. The book is always Epic, and its
  count is never multiplied.

### 3.5 Sheet notes

- The Quest types sheet lists every type with its status. `primordial_rare` and `primordial_epic` are covered by
  `kill` with `rare`/`epic`.
- Aleksi's original drafts are on the Quest drafts sheet for reference. Delete it when no longer needed.

## 4. Temperature

The code already matches the Temperature, Biomes and Insulation sheets. The Temperature sheet now has a **Scenario
check** table (columns F–M) that shows where the body settles for any biome, season, time, gear and wetness, so the
numbers below can be tested in the sheet first.

### 4.1 Agreed changes

- **Nether biomes** have their own temperatures (Biomes sheet, rows 64–68): Nether Wastes 36, Crimson Forest 32,
  Warped Forest 27, Soul Sand Valley 22, Basalt Deltas 40 °C. Code: in the Nether, look the biome up in `biomes.json`
  first and fall back to `env_nether`. The exporter already picks the rows up.
- **Heat sources per block** (Temperature sheet, Heat sources table): each block has its own warmth and reach, from the
  soul campfire (32 °C, 6 blocks) down to the magma block (6 °C, 2 blocks). Furnaces and smokers count only while lit.
  Code: export the table (new `heat_sources` map in temperature.json), replace `env_heat_source` and the fixed 5-block
  range in `BodyTemperature.heatSource` with the block's own values, and add `soul_fire`, `soul_campfire` and
  lava cauldrons to the `heat_source` tag. Drying by a heat source scales with the same warmth.
- The scenario table now has Roof and Y level columns.
- **The End is 0 °C** (was −50).
- **Altitude:** −0.27 °C per 8 blocks above Y 100 (about −1 per 30 blocks), so Jagged Peaks at Y 250 on a winter night
  is −50 °C and full leather keeps you Cold but safe.
- **Shelter:** with blocks above your head at or above Y 40, the temperature is pulled 25% toward Comfortable (new
  row "Shelter pull toward Comfortable", `env_shelter_pull`). Below Y 40 the underground pull (50%) applies as before.
  Code: new config key, add the row to the exporter's `TEMPERATURE_FACTORS`, apply it in `BodyTemperature.environment`.
- **No negative armor:** no armor has negative insulation. See 4.3 for the full climate model.

### 4.2 Bugs

- **Freezing hit length:** the sheet says a Freezing hit lasts × (1 − insulation / 50). The code divides by 100
  (`FULL_INSULATION` in `BodyTemperature`, commented as "twice a full leather set", but full leather is now 40). Use 40,
  or better, read the number from config.
- **Heat stroke damage:** damage grows from min to max over 40–100 °C, but the body rarely gets past 50 °C, so the
  max (2 HP) is never reached. Grow it over 40–50 °C instead.

### 4.3 Climate model (agreed 2026-12-20)

Aim, per biome tier at its worst (winter night or summer day, outside, dry):

| Tier | What the player needs |
|---|---|
| Coldest | Leather (or equal insulation) |
| Cold | A few leather pieces |
| Temperate | Any armor, any season |
| Warm | A few chainmail or gold pieces, or no armor |
| Warmest | Chainmail, gold, no armor, or equal heat protection |

Help without the right gear: in the cold, campfires, furnaces, a roof and staying dry; in the heat, getting wet and a
roof.

The sheet now implements this (Temperature, Biomes, Insulation, ARMOR REBALANCE and the new **Climate check** tab,
which shows every armor set at every tier):

- **One stat, Insulation**, "how much body heat the armor keeps in". Full sets: leather 40, diamond 12, netherite 12,
  copper 8, iron 8, chainmail 0, gold 0; turtle shell 2, elytra 1. No armor is negative.
- **Cold:** each point keeps 1 °C of cold out, up to Comfortable (15 °C), as now.
- **Heat:** each point traps up to 0.4 °C of heat: nothing at 25 °C, rising to the full 0.4 at 40 °C. So leather is
  fine in a temperate summer and miserable in a desert. Negative points (Permeable) still keep 1 °C of heat out each.
  Code: `TemperatureModel.feelsLike` gets the rising trap and drops the shield path for armor.
- **Body states:** Frigid at −10 °C or colder (slower movement and mining, hunger), Cold −10 to 5 °C (**hunger
  only**, no slowness), Comfortable 5–25, Warm 25–37 (hunger), Hot 37 °C and up (slower attacks, hunger). Freeze
  damage from −20 °C (was −28), heat stroke from 42 °C (was 40). Code: apply the slowness only while Frigid.
- **Wetness** weakens insulation (Dry ×1, Damp ×0.8, Wet ×0.5, Soaked ×0.25, Drenched ×0) **and** changes the
  temperature by 0 / −1 / −3 / −5 / −8 °C, which is colder in the cold and cooler in the heat. Code: new column E on the
  Temperature sheet (wetness state rows), exported as `<state>_chill`, added after insulation.
- **Drying:** 0.08 per second plus 0.025 per 10 °C above 0, so Drenched to Dry takes about 20 minutes in the cold,
  15 in temperate biomes and 10 in warm ones. Heat sources add up to 0.7 per second scaled by their warmth: about 2
  minutes at a soul campfire, 2.5 at a campfire, 5 at a furnace. Code: `dryHeatSource` scales by the block's warmth
  divided by the strongest source's.
- **Biome tiers:** the Biomes sheet shows each biome's worst cold, worst heat and tier, with editable thresholds
  (coldest ≤ −36 °C, cold ≤ −20, warm ≥ 30, warmest ≥ 37). Basalt Deltas lowered to 40 °C so it's survivable without
  armor.
- **Sidebar**, four lines: Temperature (the outside °C), Insulation (after wetness), Wetness (Dry to Drenched, always
  shown), Warmth (the body state, Freezing to Hot). Code: `BodyTemperature` sidebar lines.

### 4.4 Decided 2026-12-20 (second round)

1. **Heat sources:** the strongest adds +20 °C (soul campfire 20, campfire 16, soul fire 14, fire 12, lava 11, blast
   furnace 8, furnace 6, smoker 6, magma block 4), and they never warm the air past 25 °C (`heat_source_max_c`), so a fire
   can't make you Warm or Hot.
2. **Snow in common biomes:** Plains, Sunflower Plains, Meadow, Swamp and Flower Forest are now 14 °C, so their winter
   nights snow. Code: rerun `tools/generate_season_biomes.py` after exporting.
3. **Hunger:** +10% of normal hunger use while Cold or Warm, +20% while Frigid or Hot (`hunger_drain` = 0.1, doubled for
   the outer states). Code: scale the player's own exhaustion instead of adding a flat amount per second.
4. **Frigid:** the coldest body state is renamed Frigid (Temperature sheet row 34). Code: `TemperatureState` label, the
   exporter's `TEMPERATURE_STATES` key ("Frigid" → `freezing_at`), sidebar text.
5. **Hot starts at 37 °C** (was 36), so a 2 chainmail + 2 diamond mix stays Warm in a 35 °C savanna plateau.

## 5. Mob modifiers

All 47 modifiers are in the code. Two descriptions don't match it, and two modifiers are risky on some mobs:

- **Warding:** the description says Resistance V, which is full immunity. The code gives Resistance II
  (`warding_amplifier` = 1). Fix the description.
- **Shielded:** the description says the shield is 25% of max health, and the code does that, so Min/Max (4–10 HP)
  are ignored. **Decide:** 25% of health (and clear Min/Max), or a flat 4–10 HP.
- **Ethereal** (only takes damage from attackers within 3–5 blocks) rolls on Ghast, Phantom, Blaze, Breeze, Shulker,
  Guardian, Elder Guardian, Wither and Ender Dragon. Most of these fly or keep their distance, so they become close to
  unkillable. Proposal: remove those x's.
- **Grievous** (no healing above half health nearby) on the Warden, Wither and Dragon, and **Hindering** on the
  Ghast, can lock a fight. Bosses don't roll modifiers today because they aren't natural spawns, so this only matters
  if that changes.

## 6. Item modifiers

- **Fleet** (+ movement speed): the note says "Boots only", but it also has x's on Pickaxe, Shovel, Hoe, Fishing Rod
  and Wolf Armor. **Decide** which is right. Earlier rule: movement speed only on boots.
- Fixed in the sheet: blank template rows didn't count the Wolf Armor column.

## 7. Small sheet fixes already made

- Insulation "Try a mix" reads the wetness multipliers from the Temperature sheet, not a copy.
- Mob modifiers: Killer Bunny column, filters and counts extended to it.
- Quest types: counts cover 300 rows; new types listed.
