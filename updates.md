# Primordial: pending updates

Changes agreed in modifiers.xlsx that the code doesn't have yet. Work through each once Aleksi says the sheet is final,
then run `tools/export_defaults.py` and move the item to Done.

Items marked **Decide** need Aleksi's answer first. Everything else is agreed.

---

## Open

### Mob modifiers

- **Ethereal** (only takes damage from attackers within range, 12 blocks at I down to 3 at X) rolls on Ghast, Phantom, Blaze, Breeze, Shulker,
  Guardian, Elder Guardian, Wither and Ender Dragon. Most of these fly or keep their distance, so they become close to
  unkillable. Proposal: remove those x's.
- **Grievous** (no healing above half health nearby) on the Warden, Wither and Dragon, and **Hindering** on the
  Ghast, can lock a fight. Bosses don't roll modifiers today because they aren't natural spawns, so this only matters
  if that changes.

### Found in the 2026-12-21 review

- **Decide: Ironman chat messages.** Becoming an Ironman and dying as one are announced to everyone in chat
  ("X fell as an Ironman"). That's plaintext feedback, which Aleksi ruled out elsewhere. Keep, or show it another way
  (a sound, the dark red name going back to white)?
- **Decide: wolf armor and vanilla enchantments.** The Vanilla enchants sheet has no wolf armor x's, so wolf armor can't
  take Protection, Thorns, Unbreaking or Mending. Intended?
- **Decide: seasonal weather.** Rain and thunder run on vanilla's cycle all year; seasons only switch rain to snow.
  The old design had a rainy spring and dry summer. Add it, or leave weather alone?

### Sheet housekeeping

- Aleksi's original quest drafts are on the Quest drafts sheet for reference. Delete it when no longer needed.

---

## Done (branch `sheet-updates`)

- **Item modifier ranks I–X** from the sheet, Hasty removed, the four renames, Nightsight by light level, fractional
  insulation (lore with one decimal), the new rolls-on x's.
- **New enchantments:** Hearty, Rallying, Cushioned, Reflective, Sturdy, Marking, Reaping (counts toward area
  fatigue), Reeling, Harvesting, Felling and Veining (off while sneaking, durability per block), Sifting, Nimble,
  Prospecting, Tilling.
- **Vanilla enchants** follow the Vanilla enchants sheet (`vanilla_enchants.json`, exported with the others): Rank I/X,
  enabled, and which items each goes on. Each one is a `primordial:` copy; the vanilla enchantments themselves are
  untouched. Tables, anvils, loot, fishing, trades, mob gear and vault loot hand out the copies, and a vanilla
  enchantment found on an item converts to its copy at the rank with the closest effect (one-level ones become V). Multishot is a chance (+20% per rank, at most 2 extra arrows, 1.5° cluster,
  50% damage, no hit cooldown). Quick Charge and Silk Touch keep their tables. Wolf armor gets no vanilla enchants
  (no x's on the sheet).
- **Fire Protection replaces vanilla's:** vanilla Fire Protection converts to Primordial's wherever it turns up.
- **Mob modifier ranks I–X** from danger, numerals in the nameplate on one line, Shielded as a share of max health,
  Sunproof, Charged, Summoner and the vanilla-effect modifiers by rank. Blinking and Ethereal may have Rank I above
  Rank X.
- **Legendary boss bar** shows the nameplate straight away instead of after a reload.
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
- **Playtest round 1:** nine Diamond Nuggets craft a diamond; on-death mob modifiers (Oozing, Infested, Volatile...)
  only go off when a player, their arrow or their pet killed the mob; Magnetic is chestplate-only; the sidebar Wetness
  word turns a darker blue the wetter you are; nameplate modifier words in white; the Legendary boss bar needs line of
  sight within 32 blocks, and mobs give off big dust particles in their rarity color (Rare cyan aura, Epic denser magenta, Legendary orange ring with rising sparks); new body states
  Freezing (≤ −20 °C) and Overheating (≥ 42 °C) name the damage zones, so Frigid and Hot are warnings;
  `/primordial time rate <multiplier>` and `/primordial inspect` (held item's enchantments, or the looked-at mob's
  modifiers, rarity and danger).
