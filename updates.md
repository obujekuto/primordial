# Primordial: pending updates

Changes agreed in modifiers.xlsx that the code doesn't have yet. Work through each once Aleksi says the sheet is final,
then run `tools/export_defaults.py` and move the item to Done.

Items marked **Decide** need Aleksi's answer first. Everything else is agreed.

---

## Open

Nothing open.

---

## Done

- **Playtest improvements (2027-01-02):** Marking also helps the mob that left the mark. Names with more than four modifiers show three and count the
  rest ("+3"). The smithing table's title says the netherite upgrade takes a block, and its result shows the new item's own name.
- **Eight more mob modifiers (2027-01-02):** Berserking, Executing, Marking, Shieldbreaking, Slamming, Hooking, Howling and Scorching (coredoc section 4).
- **Mob modifiers (2027-01-02):** Hardened only cuts melee hits, and the new Arrowproof cuts projectiles. Ethereal lasts 5 s with 10 s in between. A Summoner's
  copies give no loot or XP. Bosses no longer roll modifiers that only make the fight longer (coredoc section 4).
- **Review fixes (2027-01-01):** a Hailing mob whose target dies no longer crashes the server, and Leaping and Hailing work again after a reload.
  Mobs that change type keep full health, stunned mobs no longer blink or shroud, and Volley's extra arrows match the one fired. Pitcher crops stop in
  winter, and seasons count only in the Overworld, so hoglins and striders always breed. A bad value in the food, heat source, patrol member and damage
  target files keeps the built-in entry. The Gradle wrapper is in git, so GitHub can build.
  With `loot` off, `ore_nuggets` no longer changes trades, golems or the netherite upgrade. Furnaces keep smelting quest progress when their chunk unloads.
  A minimum above its maximum puts both settings back to their defaults, and `/primordial reload` names every change that needs a restart. The Ironman
  message and two advancements follow the settings. Old kills and marks are forgotten, and brewing stands work out a brew once. Unused code is gone.
- **Hailing, Skeletons with swords, ice balls (2026-12-31):** a modifier that throws ice balls like a Frostbite, 2% of Skeletons with an iron sword,
  Wither Skeleton archers down to 2% (was 5%), and 1 ice crafts into 4 ice balls (coredoc section 4).
- **Shears and cauldrons (2026-12-31):** shears stop bamboo, saplings, crops and vines from growing, with sparks. A water cauldron turns concrete powder into
  concrete and dirt into mud (coredoc section 3).
- **Potion of Silence and hidden decorations (2026-12-31):** a feather brews Silence, whose splash mutes mobs until a splash water bottle hits them. A splash of
  Invisibility hides armor stands and item frames until they are broken (coredoc section 25).
- **Brewing and grindstone advancements (2026-12-31):** a fourth tab for brewing, one advancement for the grindstone, and the grindstone's title says what
  its slots do (coredoc sections 7 and 19).
- **Food balance redone (2026-12-30):** every food has a hunger and a saturation on the Food sheet, set by effort, stack size and
  how much its saturation heals at full hunger; weak food is never below vanilla.
  Soups and stews stack to 16, and Saturation stew needs a golden dandelion; farmers no longer sell it.
  Meals no longer give Regeneration (coredoc section 24).
- **Weaker Vindicators and Piglin Brutes (2026-12-30):** they hit for 10 instead of 13, 15 on Hard (coredoc section 4).
- **Armor and mob damage (2026-12-30):** one armor formula without a cap, no toughness and no Tough enchantment, sets of at most 20 armor, and mob damage that evens out
  as mobs get rarer, each rarity hitting at least 5% harder than the one below. Melee, Projectile and Blast Protection add armor. Legendary damage ×1.6, Armored +3 (coredoc sections 3 and 4).
- **Wither Skeleton archers (2026-12-30):** 5% of Wither Skeletons spawn with a bow, and roll ranged modifiers from their own column (coredoc section 4).
- **Elements over time (2026-12-30):** elements add nothing to the hit and deal a share of the damage after armor over 6 or 12 seconds. Fire spreads
  between monsters, poison cuts healing, frost slows. Uncommon mobs have more health and damage, and Rare and stronger ones hit harder (coredoc
  sections 3 and 4).
- **Curse of Sealing, smiths and grindstone (2026-12-30):** sealed items never gain enchantments. Armorers, toolsmiths and weaponsmiths sell plain, enchanted
  and sealed gear, 80% of the enchanted gear mobs spawned with drops sealed, and dangerous chests have 10% for a strong sealed item. The grindstone
  removes the first (top slot) or last (bottom slot) enchantment and no longer repairs (coredoc sections 7 and 14).
- **Rare and stronger mobs leave gear on the ground (2026-12-30):** they never pick up anything with durability. Piglins still barter.
- **Eight enchantments per item (2026-12-30):** `max_enchantments` 8 (was 10). Curses come on top. The Overloaded advancement asks for eight.
- **Full danger from 2,500 blocks, Illusory revealed by a hit (2026-12-30):** `gradient_blocks` 2420 (was 920), so full danger starts 2,500
  blocks from spawn, not 1,000. A player's hit ends Illusory's trick, and the mob can hide again 5 s later
  (`illusory_hit_cooldown_seconds`).
- **Food tooltips (2026-12-30):** every food shows its hunger and saturation as rows of icons, from `food.json` or vanilla (coredoc section 24).
- **Berry bushes hurt nothing (2026-12-30):** mobs are safe in them too, not only players (`berry_bushes_hurt`).
- **Wolf armor works like player armor (2026-12-30):** the wolf takes the damage, cut by armor and protections, and the armor wears
  a quarter of it per hit. New on it: Rallying, Brisk, Striding, Depth Strider, Soul Speed and Respiration (33 in all). No curses.
- **Less rain, plainer dogs (2026-12-30):** rain lasts 0.25 to 1 day, 0.5 to 10 days apart (Seasons rows on Settings). Dogs lost their
  protection from their owner and cactus, their self-healing and the softer hits on wolf armor. Soups and stews stack to 8. Ironman names
  start with a skull.
- **Brewing rebalance (2026-12-30):** one ingredient per potion, three ranks and three longer durations, stacks of 16, mixing, unstable brews,
  seven new potions, Luck on loot, enchanting and brewing, and clerics that sell ingredients (coredoc section 25). New are the
  Brewing rows on Settings and the Potions sheet.
- **Better dogs and Aleksi's sheet pass (2026-12-25):** wolf armor takes Marking, Sharpness, Stunning, Frostbitten, Venomous, Withering,
  Melee and Projectile Protection and Feather Falling (27 in all). Dogs keep up over any distance and through portals, are safe from their
  owner, cactus and berry bushes, heal out of a fight, and get armor that softens hits and mends with the owner's XP (World rows on
  Settings). Broken wolf armor no longer takes hits forever. Marking moved from fishing rods to maces, Disarming ends at 50%,
  Executing at 30%, and Channeling works in rain as in thunder.
- **Aqua Affinity and clearer tooltips (2026-12-25):** Aqua Affinity X mines underwater at exactly land speed. Aqua Affinity, Blast Protection,
  Depth Strider, Respiration, Sweeping Edge, Swift Sneak, Steadfast and Surefooted show the sheet's text in tooltips, and small
  percentages keep a decimal.
- **Surefooted X slows nowhere (2026-12-25):** ice, slime, soul sand and honey get better by rank and are like ordinary ground at X, where
  cobwebs and berry bushes let go too (`Surefooted.java`).
  Aqua Affinity starts at 25%, Unearthing ends at 1%.
- **Four enchantments and Aleksi's sheet pass (2026-12-25):** new are Gathering (tools, mined blocks go into the inventory), Beheading
  (axes, mob heads) and Brisk (leggings, speed); Swift swords no longer sweep and can't have Sweeping Edge. IDs on the sheet carry
  `primordial:`. Many values are lower at rank I, one-level vanilla enchantments work like vanilla's at VII or X, Melee and Projectile
  Protection also cut knockback, Resilient is exclusive with protections and stops at 80%, Infinity goes with Mending, Bane of
  Arthropods doesn't slow, Savage is off wolf armor and Reaping off hoes.
- **Protections and one enchantment sheet (2026-12-25):** all seven protections 4% per rank, 40% at X, so two pieces reach
  that kind's 80% cap; still one per piece. Physical Protection is Melee Protection (`melee_protection`), melee hits only as
  before. The Item modifiers sheet lists every enchantment; Type Vanilla goes to `vanilla_enchants.json`. The Vanilla enchants
  and vanilla reference sheets are gone, and ARMOR REBALANCE is one table per subject (`armor.json` has the Turtle Shell too).
- **Summoner and Illusory apart (2026-12-25):** Summoner calls 3 real copies (`value`), 70% size with half the health and damage. Illusory is
  the Illusioner's mirror spell: the mob is invisible among 4 decoys that move with it and scatter when it is hit. Borrowed attacks
  now have the vanilla wind-ups, sounds and particles a client can show. Endermites, Silverfish, Iron Golems, Polar Bears and Goats
  are always Common.
- **Mob modifiers without ranks (2026-12-25):** a mob has a modifier or it doesn't, at the old rank X value, and nameplates show no numerals.
  Rarity decides how many a mob has. The Mob modifiers sheet has one Value column to tune, `value` in `mob_modifiers.json`.
- **Borrowed attacks (2026-12-25):** 12 new mob modifiers, 60 in all, use vanilla mobs' special attacks: Fanged, Vexing, Illusory, Booming,
  Gusting, Homing, Brewing, Draconic, Ramming, Launching, Famishing and Fatiguing. A mob starts at most one every 3 seconds, and
  their damage doesn't grow with rarity. Stunning (mobs and gear) now looks and sounds like a stunned Ravager, without the roar.
- **Enchanting and anvil prices (2026-12-25):** the enchanting table charges the green number and gives about 2 ranks per 3 levels, books as many
  as gear, with new offers each morning. Anvils only charge for ranks gained, with no prior-work penalty. All prices are on the Settings sheet.
- **Easy quests stay early (2026-12-25):** Easy quests that needed the Nether, diamonds or obsidian are Medium (reward 3), nether wart is
  its own Medium Farmer quest, and the Cleric has three new Easy ones: glass bottles, candles and zombies.
- **Quest chances (2026-12-25):** quests ignore the buyer's XP level. Each task has a Chance on the Quests sheet, harder ones rarer, and
  the special tasks use it too (5 of 100 Hard books together). From XP level, Scales with level, `count_per_level` and
  `count_max_scale` are gone; tasks that scaled have fixed counts, Easy about 1.3 and Medium and Hard about 1.5 times the old base.
- **Flat level cost (2026-12-25):** every level costs 50 XP (`xp_per_level`) instead of vanilla's rising cost. Quest XP no longer
  grows with the buyer's level, and `xp_base` is 25 (was 50): half a level to 3.5 levels for a Common quest.
- **Quest difficulty (2026-12-25):** a villager's level decides whether it sells Easy, Medium or Hard Quest Books (4, 8 and
  12 emeralds), capped by the buyer's XP level. Finished quests level the villager. XP is the reward (`xp_base` 50, was 40)
  and emeralds pay back the book's price. 11 new tasks fill the thin difficulties; special tasks are 5% of Hard books.
- **Recipe book (2026-12-22):** a diamond crafts back into nine Diamond Nuggets. Every Primordial recipe unlocks in the recipe book
  when you get an ingredient, dyeing recipes share vanilla's groups, and the furnace's book shows nuggets instead of ingots.
- **Counters for every damage type (2026-12-22):** the Hardened mob modifier, 7.5–75% less physical damage; Fireproof, Frostproof, Poisonproof and Witherproof mobs never get their element's effect.
- **Weaker weapon elements (2026-12-22):** 5% of the hit per rank instead of 10%. Husks and Parched are immune to fire.
- **Tougher rare mobs and bosses (2026-12-22):** minimum health of 60 for Rare, 150 for Epic and 600 for Legendary mobs; Ender Dragon 350, Wither 525, Warden 875, all always Legendary. Pieces of split slimes and magma cubes are Common.
- **Quick Charge (2026-12-22):** ranks spread evenly and stop at a 0.5 s load at X, vanilla's best, instead of 0.2 s.
- **Multishot fix (2026-12-22):** the extra bolts bounced off a target the first bolt had just hit; now they hit it too.
- **One element per weapon (2026-12-22):** Fire Aspect or Flame, Frostbitten, Venomous and Withering exclude each other.
  Leftover enchantments that were only kept for items from earlier builds are gone.
- **Fewer tool enchantments, Permeable, recycling (2026-12-22):** Salvaging and Flinging removed, Breach back on the mace
  only; pickaxe and shovel take 15. Permeable takes 1 °C per rank (was 0.4). Shears, flint and steel, brushes, shields and crossbows smelt into nuggets.
- **Playtest fixes for the new enchantments (2026-12-22):** Momentum, Torchbearing and Quenching removed; Salvaging,
  Invigorating and Flinging added, Breach on pickaxes. Aerial on all tools, 50% at X, ground speed at most with an elytra.
  Resonant hears lapis instead of ancient debris and no longer gives a direction. Tunneling never digs below the feet.
  Right-click harvest needs a hoe; Verdant gives one growth stage. Grappling 1–10 blocks, 6 s cooldown, 5 durability.
  Broken items do nothing on a right-click.
- **At least 17 enchantments per item (2026-12-22):** 25 new Primordial enchantments, 75 in all, and existing ones spread to
  more items. Shield, elytra, pickaxe, shovel, hoe and fishing rod take 17 each, crossbow 18, wolf armor 19. No protections
  on the elytra. Stunning now also works on crossbow bolts and thrown tridents, where it did nothing.
- **Insulated and windswept hills (2026-12-22):** Insulated adds 1 °C per rank on each piece (was 0.4), so X on a full set
  matches leather's 40, and Dressed for the End of the World needs 70 (was 50). Windswept Hills and Windswept Gravelly Hills −10 °C, colder than Windswept Forest (−9).
- **Milder temperature, enchantability (2026-12-22):** caves go from halfway to 15 °C at Y 40 to all the way at Y 0; heat
  sources warm to at most 20 °C; heat hunger starts at 30 °C. Enchantability per item (`enchantability.json`): gold 40,
  chainmail 28, leather 24, copper 20, iron 12, diamond and netherite 4.
- **Climate and protections (2026-12-22):** new body temperature steps (−20, −15, 0, 25, 41, 45). Hot slows movement and
  mining and pulses Darkness instead of slowing attacks. Set insulation: leather 40, copper 20, iron 10, diamond 6, the
  rest 0. Savannas 30 °C (40 in summer), the Nether 40 except Soul Sand Valley. All seven protections 2% per rank and
  one per piece; Insulated and Permeable exclude each other. Fire Protection now works on players, where it did nothing.
- **Time commands and anvil (2026-12-22):** `/primordial time daylength` and `nightlength` set the minutes and save them
  to `world.json`. Anvil costs stay capped at 39 levels: from 40 the vanilla client writes "Too Expensive!".
- **One difficulty system (2026-12-22):** danger rises with distance from world spawn, 20% just outside the safe area to
  100% at 1,000 blocks (`gradient_start_danger`, `gradient_blocks`); a Nether block counts as 8, the End is wild
  everywhere. The sidebar's first line shows it as a percentage. Settling works as before on top. Vanilla's regional and clamped regional difficulty follow danger instead
  of the world's age and inhabited time.
- **Climate and nameplates (2026-12-22):** the sidebar's Temperature is now the body's temperature, colored by how
  cold or hot it is, replacing the outside temperature and the Warmth line; players no longer see state names. The hunger
  bar shakes while temperature costs hunger. Wetness is a whole number from 0 to 100. Common mobs have no nameplates. A day lasts 20 minutes, a night 10.
- **Quests, round two (2026-12-22):** favor, objectives and reward on one page; one verb per kind of task; 14 mixed tasks
  with two objectives; a chat message on turn-in. Rarity asks for less (×1.25/×1.5/×2), the easiest tasks for more.
- **Quest rework (2026-12-22):** Quest Books are readable written books with the green icon and a villager's request inside
  (Book text column); right-clicking no longer makes them vanish on the client. Task rewards rated 1–8 by difficulty and how
  easy they are to cheese, XP from `xp_base` (40) instead of the buyer's next level, emeralds base 2 (was 4). A fourth
  book closes the trades with a message. A bell when done, a cheer and fanfare when turned in.
- **Round of 2026-12-22 decisions:**
  - Marking marks one target per player for 10 s (`mark_seconds`): 3–30% more damage from everything.
  - Elytra flight at 0.015 (was 0.03) with no gain from sprinting; Cushioned removed, since nobody glides any more.
  - Quick-drying merged into Waterproof, Parrying's Weakness
    doubled (5 s at rank X), Silk Touch weight 6.
  - All enchantment weights rebalanced in five steps: 20 basic, 10 common, 6 situational or weak, 3 rare, 2 very rare.
    The Vanilla enchants sheet has a Weight column now. Enchantment values stay off items (too much text).
  - Abandoned chunks turn wild again over `abandon_hours` (96) without players nearby; spawn stays safe.
  - Physical Protection is the only Protection the game hands out: 3.2% per rank, V matching vanilla's IV.
  - The sidebar title is colored by local danger, green to red.
  - Structure chests roll loot by how dangerous the structure is (Chest loot sheet, `chest_danger.json`), not the area.
  - Patrol size follows danger, and settled land only sends Pillagers. Fixed patrols never bringing anyone but
    Pillagers.
- **Protection is melee-only (2026-12-22):** it cuts melee hits and nothing else (`#primordial:melee`). Off wolf armor
  again, since wolf armor already takes melee hits whole and Protection had nothing left to cut.
- **Round of 2026-12-21 decisions:**
  - Wolf armor takes vanilla's Protection, Blast Protection, Thorns, Unbreaking and Mending (wolf armor x's on the
    Vanilla enchants sheet) and both curses.
  - Ironman: `/primordial ironman` explains it and `/primordial ironman confirm` within 30 seconds turns it on; no
    "is now an Ironman" broadcast. "X fell as an Ironman" adds "after 3h 12m" once that life passed an hour of play.
  - Ethereal no longer rolls on Phantom, Breeze, Vex, Blaze, Ghast, Wither and Ender Dragon. Grievous and Hindering
    stay on the bosses.
  - Spring and autumn rain more often (`spring_autumn_clear_weather` 0.5: clear spells half as long); summer and
    winter keep vanilla weather.
  - Best Dressed at 50 insulation, confirmed.
  - Quest drafts sheet deleted; old-world compatibility code removed (playtest worlds start fresh).
- **Item modifier ranks I–X** from the sheet, Hasty removed, the four renames, Nightsight by light level, fractional
  insulation (lore with one decimal), the new rolls-on x's.
- **New enchantments:** Hearty, Rallying, Cushioned, Reflective, Sturdy, Marking, Reaping (counts toward area
  fatigue), Reeling, Harvesting, Felling and Veining (off while sneaking, durability per block), Sifting, Nimble,
  Prospecting, Tilling.
- **Vanilla enchants** follow the Vanilla enchants sheet (`vanilla_enchants.json`, exported with the others): Rank I/X,
  enabled, and which items each goes on. Each one is a `primordial:` copy; the vanilla enchantments themselves are
  untouched. Tables, anvils, loot, fishing, trades, mob gear and vault loot hand out the copies, and a vanilla
  enchantment found on an item converts to its copy at the rank with the closest effect (one-level ones become V). Multishot is a chance (+20% per rank, at most 2 extra arrows, 1.5° cluster,
  50% damage, no hit cooldown). Quick Charge and Silk Touch keep their tables.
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
