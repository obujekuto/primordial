# Primordial: pending updates

Changes agreed in modifiers.xlsx that the code doesn't have yet. Work through each once Aleksi says the sheet is final,
then run `tools/export_defaults.py` and move the item to Done.

Items marked **Decide** need Aleksi's answer first. Everything else is agreed.

---

## Open

### Mob modifiers

- **Shielded:** the description says the shield is 25% of max health, and the code does that, so Min/Max (4–10 HP)
  are ignored. **Decide:** 25% of health (and clear Min/Max), or a flat 4–10 HP.
- **Ethereal** (only takes damage from attackers within 3–5 blocks) rolls on Ghast, Phantom, Blaze, Breeze, Shulker,
  Guardian, Elder Guardian, Wither and Ender Dragon. Most of these fly or keep their distance, so they become close to
  unkillable. Proposal: remove those x's.
- **Grievous** (no healing above half health nearby) on the Warden, Wither and Dragon, and **Hindering** on the
  Ghast, can lock a fight. Bosses don't roll modifiers today because they aren't natural spawns, so this only matters
  if that changes.

### Item modifiers

Balance pass, 2026-12-20. Values are at rank X. Changed cells in the sheet are orange with a "was ..." comment. New rows
are green with On? = N until approved.

**Changed**
- **Reinforced** max +3 → +2 armor. Rank X on four pieces gave +12 armor on top of Protection X.
- **Vital** max +4 → +2 HP. Five pieces gave +20 HP, double vanilla health.
- **Insulated** max +10 → +4, **Permeable** max −10 → −4. +10 a piece let netherite (12) pass leather (40); now
  netherite tops out at 28, so leather stays the warm armor. Permeable never takes a piece below 0.
- **Resilient** max 40% → 25%, so chest plus legs reach 50% shorter debuffs instead of 80%.
- **Stunning** max 25% → 15% stun chance.
- **Hasty** set to N: it is vanilla Efficiency.
- **Steadfast** off Fishing Rod. **Fleet** is now Boots and Wolf Armor only (answers the earlier Decide).

**New (proposed, On? = N)**
- Hearty (helmet): more food saturation, helps with cold and heat hunger drain.
- Second Wind (chestplate): Regeneration II below 30% health, 60 s cooldown.
- Cushioned (elytra): less wall collision damage.
- Reflective and Sturdy (shield): send blocked projectiles back; shorter axe disable.
- Marking (bow, crossbow, trident): Glowing on hit.
- Reaping (melee): kills restore hunger, under area fatigue.
- Hooked (fishing rod): stronger pull on mobs.
- Harvester (hoe), Treefeller (axe), Veining (pickaxe), Sifting (shovel): tool utilities. Treefeller and Veining are
  off while sneaking and use durability per block.

**Decide**
- Fire Protection has the same name as the vanilla enchantment. If it replaces vanilla Fire Protection, the vanilla one
  should be removed from tables and loot; otherwise rename it.
- Which of the new ones to turn on.

Also fixed earlier in the sheet: blank template rows didn't count the Wolf Armor column.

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
