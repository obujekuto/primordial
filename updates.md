# Primordial: pending updates

Changes agreed in modifiers.xlsx that the code doesn't have yet. Work through each once Aleksi says the sheet is final,
then run `tools/export_defaults.py` and move the item to Done.

Items marked **Decide** need Aleksi's answer first. Everything else is agreed.

---

## Open

### Mob modifiers

- **Shielded:** settled by the ranks below (2.5% of max health per rank).
- **Ethereal** (only takes damage from attackers within range, 12 blocks at I down to 3 at X) rolls on Ghast, Phantom, Blaze, Breeze, Shulker,
  Guardian, Elder Guardian, Wither and Ender Dragon. Most of these fly or keep their distance, so they become close to
  unkillable. Proposal: remove those x's.
- **Grievous** (no healing above half health nearby) on the Warden, Wither and Dragon, and **Hindering** on the
  Ghast, can lock a fight. Bosses don't roll modifiers today because they aren't natural spawns, so this only matters
  if that changes.

### Item modifiers

Balance pass, 2026-12-20. Changed cells in the sheet are orange with a "was ..." comment.

**Ranks I–X for every modifier** (agreed). Min/Max are now headed Rank I and Rank X; the value rises evenly between
them, as `ModifierDefinition.value` already does. Every modifier now has 10 real ranks with a clean step per rank
(for example Reinforced +0.2 armor per rank, Felling +8 logs per rank). The new **Ranks** sheet shows the value at
every rank and says in words what higher ranks do. Not everything is a percentage: seconds, blocks, logs, ores, crops
and light levels are flat values.
- **Nightsight** gets ranks: Night Vision turns on at light level 3 or lower at I, up to 12 or lower at X. Code:
  check the light level at the player each second instead of always-on.
- **Reaping** is a chance that a kill restores 2 hunger.
- **Harvesting** counts crops (2 to 20) instead of a radius.
- **Insulated / Permeable** step 0.4 per rank, so insulation points become fractional. Code: `BodyTemperature.points`
  returns a double; lore shows one decimal.

**Lowered** (at rank X): Reinforced +2 armor, Vital +2 HP, Insulated +4, Permeable −4, Resilient 25%, Stunning 15%,
Reaping 30% (3% per rank).

**Removed:** Hasty (it's vanilla Efficiency). Delete it from the code and from item_modifiers.json.

**Renamed** to the adjective form: Hooked → Reeling, Second Wind → Rallying, Treefeller → Felling, Harvester →
Harvesting (ids too; none of them are coded yet).

**Rolls on, evened out** (counts include vanilla enchants, see the bottom rows of Item modifiers): armor 20/20/20/23,
melee 20–21, bow 17, crossbow 16, tools 8–9, elytra and shield 9, fishing rod 6, wolf armor 10.
- Magnetic: Chestplate only.
- Boots: Steadfast off; Springy moved to Leggings. Chestplate: Resilient off (Leggings keep it).
- Axe: Reaching, Long-armed and Smelting off. Spear: Stunning off. Crossbow: Stunning on.
- Bow and Crossbow: Reaping on.
- New: **Nimble** (bow draws 3% faster per rank), **Prospecting** (pickaxe, +0.2% per rank that stone gives coal,
  raw copper or raw iron), **Tilling** (hoe, +2 blocks per rank, not while sneaking).

**Vanilla enchants** now have their own sheet with ranks I–X lined up with ours, the vanilla top level for comparison,
and the items they go on. Code: replace today's scaling (vanilla's formula carried on to X, one-level ones at V) with
the sheet's Rank I/Rank X, plus an exporter step for the sheet. Changes from today, among others:
- Sharpness +0.4 per rank (X = +4; vanilla V = +3), Smite and Bane +1.5, Power +15%.
- Efficiency +2.6 per rank, so X matches vanilla V instead of going far past it.
- Unbreaking +9% saved per rank (X = 90%); Protection 2% per piece per rank, so four pieces at X hit the 80% cap.
- Fortune and Looting +0.3 per rank, the fraction is a chance of the next level.
- Multishot is chance-based, like Warframe: +20% per rank, 100% is one extra arrow and the rest a chance of one
  more. At most 2 extra arrows (X = vanilla). Extra arrows fly in a tight cluster around the main one (1.5° spread
  instead of vanilla's 10° fan, `PROJECTILE_SPREAD`) and skip the target's hit cooldown so all of them can land on one
  mob, each extra arrow dealing 50% damage. Without the cooldown skip, clustered arrows would just bounce off. Quick Charge and Silk Touch keep their tables. Thorns is Chestplate only; check the x's for the rest.

**Fire Protection replaces vanilla's** (agreed). Code: take `minecraft:fire_protection` out of enchanting tables,
loot, villager trades and the random enchant pool; existing vanilla Fire Protection on items stays as it is.
**Fire Resistance potion** stays vanilla: full immunity to fire and lava damage, and no effect on body temperature,
Hot, or heat stroke. Heat stroke damage still pauses while the player is on fire, as today.

### Mob modifiers with ranks (agreed 2026-12-20)

- Every mob modifier has ranks I–X. Min/Max are now headed Rank I and Rank X on Mob modifiers; the Ranks sheet shows
  every rank and what higher ranks do. Rank X is close to the old Max; Rank I is much weaker, for the safe areas.
- **Rank from danger:** about 1 + 9 × the area's danger, give or take 1 at random, between I and X. A modifier with a
  From danger above 0 starts at the rank that danger gives.
- **Shown in the name:** each modifier with its rank in Roman numerals, e.g. "Fiery X Ethereal III Zombie", still on
  one line. Item enchantments already show ranks this way.
- Flags and on/off modifiers got ranks too: Sunproof burns 10% less per rank, Charged adds blast power up to a
  charged creeper at X, Summoner is a chance, and the vanilla effects (Infested, Oozing, Weaving, Windcharged) trigger
  rank × 10% of the time, always at X.
- **Blinking** (cooldown 15 → 6 s) and **Ethereal** (range 12 → 3 blocks) get stronger as the number goes down, so
  their Rank I is larger than Rank X. Code: allow that in the config check.
- **Shielded** settled: the shield is 2.5% of max health per rank, 25% at X. This answers the Decide above.

### Sheet housekeeping

- Aleksi's original quest drafts are on the Quest drafts sheet for reference. Delete it when no longer needed.

---

## Done (branch `sheet-updates`)

- **Patrols:** any illager can join, with the sheet's weights, danger and size gates and caps (1 Ravager, 1
  spellcaster, 2 heavy). A Ravager is ridden by a Pillager or Vindicator from its patrol. Patrol Evokers drop a Totem
  25% of the time. New `patrols.json` (rules) and `patrol_members.json` (composition).
- **Killer Bunny:** natural rabbits turn evil at 1% where danger is at least 25%, and roll modifiers from the Killer
  Bunny column. Quest `butcher_killer_bunny` with With `killer`.
- **Quests:** Picks (`|` choices, `+` groups), `{target}` names in the lore, all 28 new types, the With conditions
  `killer`, `rare`/`epic`/`legendary`, `winter`, `raining`, `cold`/`hot`, and special quests (2% of books, always
  Epic, count never multiplied).
- **Climate model:** one-stat insulation, the rising heat trap, Frigid/Cold/Warm/Hot thresholds, slowness only while
  Frigid, hunger +10%/+20% of the player's own use, wetness multiplier plus chill, the new drying rates, per-block
  heat sources (`heat_sources.json`, replaces the `heat_source` tag; strongest +20, never past 25 °C), shelter pull,
  Nether biome temperatures, the End at 0 °C, altitude −0.27 per 8 blocks, and the four sidebar lines.
- **Common biomes snow:** Plains, Sunflower Plains, Meadow, Swamp and Flower Forest at 14 °C; seasonal biomes
  regenerated.
- **Bugs:** Freezing hit length scales by the full leather set's insulation (and a full set stops it); heat stroke
  damage grows over 42–50 °C.
- **Warding** description says Resistance II.
