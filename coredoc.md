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
25. [Brewing](#25-brewing)
26. [Terrain](#26-terrain)

The modifier list, insulation values and rarity tables live in [`modifiers.xlsx`](modifiers.xlsx).

---

## 1. Design principles

- Common, Uncommon, Rare, Epic and Legendary are shared rarity tiers for items and mobs.
- A mob's rarity decides how many modifiers it has. An item's rarity follows the sum of its enchantment ranks.
- There are no levels. Health and XP work as in vanilla.
- The wild is dangerous, more so the further it is from world spawn, and it calms down where players spend time. Chunks players have lived in for hours spawn few modified mobs; the area around world spawn spawns none.
- Rare and stronger mobs are rare events with real rewards: enchanted books, and for Legendary mobs a guaranteed prize.
- Equipment provides insulation points; each keeps 1 °C of cold out. There are no separate cold or heat resistance values, and no armor warms and cools at once.
- Wetness weakens insulation, down to nothing when Drenched, and chills the player.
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
- Ranks go up to X, and an item holds at most 8 enchantments (`max_enchantments`). Curses come on top and add nothing to its rarity.

---

## 3. Item modifiers

Item modifiers are **Primordial enchantments** (`primordial:reaching`, `primordial:insulated`, ...), 76 of them by default (Item modifiers sheet, `item_modifiers.json`). They work like vanilla enchantments: the enchanting table, villagers, books, chest loot and the anvil hand them out, and each item type only takes the ones that make sense for it (Fleet only on boots and wolf armor, Grappling only on fishing rods). Every item type can take at least 17, vanilla copies included and curses left out, except the pickaxe, shovel and shield with 16.

- Every one has ranks I to X. Its value rises evenly from Rank I to Rank X on the sheet; the Ranks sheet shows every rank. A few get stronger as the number falls (a shorter cooldown).
- They never duplicate a vanilla enchantment or effect.
- Categories: combat (Reaching, Swift, Keen, Savage, Executing, Stunning, Marking, Reaping, Nimble, Velocity, Avenging, Disarming, Beheading), on-hit elements and effects (Frostbitten, Venomous, Withering, Crippling, Weakening, Vampiric), defense (Reinforced, Steadfast, Vital, Resilient, Rallying, Spiked, Parrying, Reflective, Sturdy, Repelling, Ready, Wide, Marching, and Melee, Fire, Frost, Poison and Wither Protection), movement (Fleet, Brisk, Springy, Striding, Surefooted, Buoyant, Grappling), climate (Insulated, Permeable, Waterproof), and utility (Hearty, Nightsight, Long-armed, Smelting, Magnetic, Bountiful, Reeling, Harvesting, Felling, Veining, Sifting, Prospecting, Tilling, and the tool enchantments below).
- Where a vanilla attribute exists (movement speed, armor, max health), the enchantment adds an attribute modifier, so vanilla clients show it in the tooltip. The rest work in server code and are described in the item's lore.
- Elytra take no protections, and nothing that makes flight faster or longer: they are for building, not travel. Buoyant only shortens the 3 seconds a flier is grounded after a hit.
- **Swift** gives 2–20% attack speed. A sword with it makes no sweeping attacks and can't hold Sweeping Edge; axes, spears, maces and tridents never sweep, so they only gain.
- **Surefooted** boots take 10–100% off the slide on every kind of ice and off the slowdown on slime, soul sand and honey. At X all of them walk like ordinary ground (ice then gives no extra speed when jumping along it, and honey still lowers jumps), and cobwebs and berry bushes don't slow the player or hurt either. Those two work only at X, since the game has no in-between. The player's own client does the moving, so near a Surefooted X player it is shown an empty block with a block display of the cobweb or bush in its place; hitting one brings the real block back to mine. Powder snow is not covered.
- **Brisk** leggings walk 1–10% faster everywhere. With Fleet boots (15% at X) that is 25%, half of what Soul Speed X gives on soul blocks.
- **Beheading** axes have a 0.5–5% chance that a mob they kill drops its head: zombies, skeletons, wither skeletons, creepers and piglins, the mobs whose head is an item. Area fatigue lowers it, and summoned copies drop none.
- **Resilient** shortens harmful effects by 2.5–25% per piece, at most 80% (`resistance_cap`). It never lowers a hit's damage, and a piece holds either it or a protection.
- Stunning works on every hit with the weapon that has it, crossbow bolts and thrown tridents included, on a blocked melee hit with a shield, and on what a fishing hook catches. The stun is the Ravager's, without its roar (section 4).
- Marking marks one target per attacker for 10 seconds (`mark_seconds` in `combat.json`), or until it dies. A marked target glows and takes 3% (I) to 30% (X) more damage from everything. The hit that marks gets no bonus, hitting the target again with the Marking weapon starts the time over, and hitting another one moves the mark. Marks from several players don't add up: the strongest counts.

**Shield, tool and rod enchantments** (value at rank I to X):

| Enchantment | On | What it does |
|---|---|---|
| Repelling | Shield | A blocked melee attacker is knocked back, strength 0.15–1.5 |
| Marching | Shield | 6–60% faster walking while blocking |
| Ready | Shield | Blocks 10–100% sooner after raising it (vanilla takes 0.25 s) |
| Wide | Shield | Blocks 6–60° further to each side (vanilla covers 90°) |
| Avenging | Shield | The first melee hit within 3 s of a block deals 5–50% more |
| Aerial | Elytra, pickaxe, axe, shovel, hoe | Takes away 5–50% of the slower mining off the ground; elytra and tool add up, to ground speed at most |
| Buoyant | Elytra | Grounded 5–50% shorter after a hit |
| Gathering | Pickaxe, axe, shovel, hoe | 10–100% chance that a mined block goes straight into the inventory, and drops if it doesn't fit. Only with the right tool: one that mines the block faster, or a hoe on ripe crops. Counts for every block Veining, Felling, Excavating, Tunneling and Pruning break, and after Smelting |
| Invigorating | Pickaxe | 10–100% chance that mining an ore heals 2 health; not with Silk Touch, which could mine the same ore again |
| Tunneling | Pickaxe | 10–100% chance that stone broken above foot level takes the stone below it along, never below the feet |
| Resonant | Pickaxe | Breaking stone chimes when diamond, emerald or lapis ore is within 1–10 blocks. The sound comes from the player and is always the same, so it doesn't tell where |
| Excavating | Shovel | Breaks 1–10 more of the same block, level with it or above |
| Unearthing | Shovel | Archaeology loot in dirt, sand and gravel, 0.2–1% per block |
| Trailblazing | Shovel | Turns 2–20 more blocks to path |
| Pruning | Hoe | Breaks 2–20 more leaves |
| Sowing | Hoe | Right-click on farmland plants 1–10 seeds, the other hand's first |
| Verdant | Hoe | 5–50% chance that a crop replanted by a harvest starts one stage grown |
| Foraging | Hoe | 0.5–5% chance of fruit in leaves or vegetables in grass |
| Shepherding | Hoe | Cows, pigs, sheep, chickens and goats within 1–10 blocks follow |
| Grappling | Fishing rod | The hook holds on to walls and reels the angler in, up to 1–10 blocks, for 5 durability and a 6 s cooldown; not in elytra flight |
| Discerning | Fishing rod | 10–100% chance that junk is a fish instead |
| Barbed | Fishing rod | Bites last 20–200% longer |
| Disarming | Fishing rod | 5–50% chance that a hooked mob loses its held item, which drops at its usual chance |

Right-click harvesting (`right_click_harvest` in `world.json`) needs a hoe in the main hand, so Verdant, Bountiful and Sowing come into play.

Shears stop plants from growing, as vanilla's do with kelp and the vines that grow at a tip: bamboo (its top), saplings, crops, stems, nether wart, cocoa, berry bushes and vines (the connected patch, up to 256 blocks). Each use costs 1 durability, and wax sparks show every plant that stopped, vanilla ones included. Random ticks and bees skip a sheared plant until it is gone or harvested; bone meal still works, except on bamboo. The plants are in the tag `primordial:stopped_by_shears`.

Concrete powder dropped into a water cauldron becomes concrete, and dirt, coarse dirt and rooted dirt become mud, a whole stack at once. No water is used up, as with powder placed next to water.

Tilling, Trailblazing, Sowing, Tunneling, Excavating, Pruning, Felling, Veining and Shepherding stop while sneaking.

**How often each appears** is its weight, the same for the enchanting table, chest loot and book drops. The higher its weight among those an item can take, the more often it's picked:

| Weight | Kind | Enchantments |
|---:|---|---|
| 20 | Basic | Sharpness, Power, Efficiency, Density, Melee Protection |
| 10 | Common, always useful | Swift, Keen, Savage, Executing, Reinforced, Insulated, Projectile Protection, Feather Falling, Unbreaking, Quick Charge, Barbed and the like |
| 6 | Situational or weak | The element protections, Smite, Looting, Fortune, Silk Touch, Marking, Waterproof, Velocity, the shield ones, Aerial, Enriching, Foraging and the like |
| 3 | Rare, unique | Reaching, Long-armed, Fleet, Springy, Striding, Brisk, Gathering, Beheading, Frostbitten, Venomous, Smelting, Magnetic, Reflective, Harvesting, Tilling, Tunneling, Sowing, Grappling, Multishot, Riptide and the like |
| 2 | Very rare | Vampiric, Withering, Stunning, Rallying, Nightsight, Felling, Veining, Resonant, Excavating, Infinity, Mending |

**Enchantability** (`enchantability.json`, the ARMOR REBALANCE sheet) decides how many bonus ranks the enchanting table gives for the same price, 1% per point, and how good enchanted chest gear is. Weaker materials get more, so players keep them longer. Chests use vanilla's rule, which only counts every 4 points, so all values are multiples of 4:

| Enchantability | Gear |
|---:|---|
| 40 | Gold gear, Turtle Shell |
| 28 | Chainmail armor |
| 24 | Leather armor |
| 20 | Copper gear |
| 16 | Wooden tools, Bow, Crossbow, Trident, Mace, Fishing Rod |
| 12 | Iron gear |
| 8 | Stone tools |
| 4 | Diamond and netherite gear |
| 1 | Book |

**Vanilla enchantments** are ranked I to X as well (Item modifiers sheet, Type Vanilla, `vanilla_enchants.json`), through `primordial:` copies of each one. Vanilla's own enchantments stay untouched: tables, anvils, loot, fishing, trades, mob gear and vaults hand out the copies, and a vanilla enchantment found on an item converts to its copy at the rank with the closest effect, so Mending becomes VII and Silk Touch X. Melee Protection and Fire Protection are Primordial's own and replace vanilla's Protection and Fire Protection. Infinity and Mending go together. Aqua Affinity mines underwater at 25% of land speed at I and exactly land speed at X (everyone has 20% without it). Where vanilla's attribute line would show a number that means little, the item's tooltip says it the sheet's way instead: "100% Underwater Mining", "15% Knockback Resist", "+50s Breath". Wolf armor takes the copies that do something on a wolf (section 22).

### Elements

Besides the physical hit there are four elements: fire, frost, poison and wither.

- A weapon's element enchantment (Fire Aspect or Flame, Frostbitten, Venomous, Withering) and a mob's element modifier (Fiery, Frostbitten, Venomous, Withering) add nothing to the hit itself. They start damage over time, worth a share of the health the hit took after armor. A weapon holds only one of these enchantments. A mob's main element counts in full and a second one a third (`secondary_element_share`).

| Element | Weapon, per rank | Weapon, rank X | Mob | Lasts | Extra, at rank X and from mobs |
|---|---:|---:|---:|---:|---|
| Poison | 7% | 70% | 80% | 6 s | The target heals 50% less, from anything. Never kills |
| Fire | 4.5% | 45% | 75% | 6 s | A burning mob lights up to 3 hostile mobs it touches |
| Wither | 6% | 60% | 80% | 12 s | Almost nothing is immune |
| Frost | 2.5% | 25% | 30% | 12 s | 20% slower movement, 30% slower attacks |

- The damage comes once a second, through armor and the hurt cooldown, and doesn't use that cooldown up. Every hit runs its own timer, so fast and slow weapons both get their full share. Different elements run together.
- The healing cut and the slowness grow by a tenth per rank. The strongest hit counts; they don't add up. The attack slowness on a player is always the full 30%, because it belongs to the Freezing effect.
- Fire that spread doesn't spread again. It never reaches players, villagers, pets or animals, and never sets blocks alight.
- The target shows vanilla's flames, Poison, Wither or Freezing. While an element runs, it replaces vanilla's own damage of that effect. Losing the effect ends the element: water or rain puts out fire, milk ends the rest.
- Mobs have no attack speed, so frost makes them skip part of their goals' ticks. Mobs with a brain, such as piglins, only move slower.
- The shares are balanced so the four score about the same on a tough mob: total damage, less for a slow one, times the extra effect and the share of mob kinds it works on.
- Every element has mobs that are immune to it. Undead ignore poison and frost; spiders, cave spiders and nautiluses poison; polar bears and snow golems frost; blazes, magma cubes, ghasts, Husks, Parched, wither skeletons, zombified piglins, zoglins, striders, shulkers, vexes, the Warden and the Ender Dragon fire; wither skeletons and the Wither wither. All but Husks and Parched are vanilla's. A mob that rolled an element resists it by half, and Fireproof, Frostproof, Poisonproof and Witherproof mobs by 75%.
- Those four modifiers also keep their element's effect off the mob: burning (sunlight included), Freezing and powder snow, Poison, Wither. **Hardened** is the same against melee hits and **Arrowproof** against projectiles (arrows, tridents, thrown things, fireballs): 75% less, after armor, and the element that follows is smaller with it.
- 60% of naturally spawned mobs and loot weapons hit physically (`physical_main_chance`); the rest carry a main element. Some mobs always have theirs: blazes, magma cubes, ghasts and husks fire, strays frost, cave spiders and bogged poison, wither skeletons and the Wither wither. Rare and stronger mobs may carry a second element.
- Fire, Frost, Poison and Wither Protection on armor, and the Fireproof, Frostproof, Poisonproof and Witherproof mob modifiers, cut that element's damage and its extra (at most 80%, `resistance_cap`), and shorten Poison, Wither and Freezing from other causes, such as potions. Melee Protection (`melee_protection`), which takes vanilla Protection's place, only cuts melee hits: not elements, projectiles, explosions, falls, cactus or anything else. The four element protections give 4% per rank on each piece, 40% at X, with an 80% cap each. Melee, Projectile and Blast Protection add 2 armor per rank against their kind of damage instead, 20 at X (see Armor below). A piece can have only one of the seven. No protection covers magic (evoker fangs, guardian beams, potions of Harming), dragon breath, lightning or sonic booms.

---

### Armor

One formula, for players, mobs and wolves (`armor_half` in `combat.json`), balanced for Hard:

- **Defense** is the armor points plus the armor that Melee, Projectile or Blast Protection adds against this hit. It blocks defense / (defense + 10) of the hit, the same share of a small hit as of a big one. There is no cap: each point helps a little less than the last.
- **No toughness.** No item or mob modifier gives any, and the attribute does nothing. Vanilla's is taken off every item.
- No set gives more than 20 armor, because the armor bar shows no more. Reinforced and the protections still count above 20.
- Breach takes its share off the armor points, up to 60%, and not off protections.
- Melee and Projectile Protection also take 4% per rank off the hit's knockback, at most 80%. Blast Protection takes off 7.5% per rank.
- Elements, magic, falls and drowning skip armor, as in vanilla.

| Set | Helmet / chestplate / leggings / boots | Armor | Blocks | Creeper up close on Hard |
|---|---|---:|---:|---:|
| Leather | 1 / 2 / 2 / 1 | 6 | 38% | 40.3 |
| Copper | 2 / 3 / 3 / 1 | 9 | 47% | 33.9 |
| Gold | 2 / 4 / 3 / 1 | 10 | 50% | 32.2 |
| Chainmail | 2 / 5 / 3 / 1 | 11 | 52% | 30.7 |
| Iron | 2 / 5 / 5 / 2 | 14 | 58% | 26.9 |
| Diamond | 3 / 7 / 5 / 3 | 18 | 64% | 23.0 |
| Netherite | 3 / 8 / 6 / 3 | 20 | 67% | 21.5 |
| Rank X netherite (Reinforced X) | | 28 | 74% | 17.0 |
| with 1 / 2 / 4 matching protections X | | 28 | 83% / 87% / 92% | 11.1 / 8.3 / 5.5 |

A creeper next to its target does 64.5 on Hard, so it kills a player with 20 health through every plain set. It takes 8 off a player in rank X netherite with two pieces of Blast Protection X.

## 4. Mob modifiers

Mobs can spawn with random modifiers according to their rarity: 70 by default (Mob modifiers sheet, `mob_modifiers.json`). Each modifier is only allowed on mobs it makes sense for (a ranged-only modifier never rolls on a zombie, and Sunproof only rolls on undead that burn in daylight), and some only roll where danger is high enough (`from_danger`).

- **No ranks.** A mob has a modifier or it doesn't, always at the Value on the sheet, so its rarity alone says how much it carries. Danger decides which modifiers can roll and how likely each rarity is, not how strong a modifier is. Blinking and Ethereal get stronger as their value falls.
- **Ethereal** comes in spells: with a target, the mob is ethereal for 5 s, then not for 10 s (`ethereal_seconds`, `ethereal_cooldown_seconds`, `combat.json`). During a spell only attackers within 3 blocks can hurt it. A vex's cry starts one and white sparks show it. It doesn't roll on flying or hovering mobs (Phantom, Breeze, Vex, Blaze, Ghast), which are hard to reach.
- **Bosses** (Ender Dragon, Wither, Warden, Elder Guardian) never roll modifiers that only make the fight longer: Hardened, Arrowproof, Ethereal, Elusive, Armored, Shielded, Regenerating, the four element resistances, Healer and Warding. Vampiric stays, since it only heals a boss that hits, and so do Thorned, Grievous and Hindering. They can roll Berserking, Executing, Marking and, except for the Ender Dragon with its many Endermen, Howling. The Warden can also roll Slamming, Hooking and Scorching, and the Elder Guardian Hooking.
- **Borrowed attacks** use a vanilla mob's special attack, with its look and sound. They need the target in sight and start 3 seconds apart at the least, together with Bombardier and Stormcaller, so a Legendary can't use them all at once. Their damage is fixed: rarity, Brutal, Precise, elements and on-hit modifiers don't add to it, because most of it ignores armor. It only reaches the target and, when that is a player, other players, so mobs don't turn on each other.

| Modifier | From | What it does | Value | From danger |
|---|---|---|---|---:|
| **Fanged** | Evoker | A line of fangs toward you, or two rings when you are within 3 blocks. 6 damage, every 8 s | 16 fangs, 1.25 blocks apart | 0.5 |
| **Vexing** | Evoker | Calls 2 vexes with 4 health, at most every 40 s and never while its last ones live. No loot, XP or area fatigue from them | last 30 s | 0.75 |
| **Illusory** | Illusioner | The mob turns invisible, gear and nameplate too, among 4 decoys that face and move as it does, up to 3 blocks away. Only the mob can hurt or be hurt; arrows fly through decoys, and a swing at one hits the mob if it stands behind. A player's hit on the mob reveals it, and it can hide again `illusory_hit_cooldown_seconds` (5) later; other damage only pulls the decoys into it before they spread out anew. Every 30 s if no player hits it | last 20 s | 0.5 |
| **Booming** | Warden | A sonic boom after a 1.7 s charge you can hear, within 15 blocks, every 10 s. Blocks stop it, unlike the Warden's. Never at a stunned or levitating target | 8 damage | 0.75 |
| **Gusting** | Breeze | Wind charges: 1 damage and a strong push | 6 a minute | 0.25 |
| **Homing** | Shulker | One homing bullet at a time, at most every 12 s: 4 damage and Levitation. Hitting it destroys it | 10 s of Levitation | 0.5 |
| **Brewing** | Witch | Splash potions of Slowness, Poison or Weakness, never one you already have, every 10 s | 20 s | 0.25 |
| **Hailing** | Frostbite | Ice balls while it walks toward you, from 2 to 16 blocks away: 2 to 3 damage. Frostbites never roll it | every 1.5 s | 0.25 |
| **Draconic** | Ender Dragon | A fireball that leaves a cloud of dragon's breath, 3 damage a second inside, every 15 s. Not on undead, which it would heal | stays 10 s | 0.5 |
| **Ramming** | Goat | A snort, then a straight charge from 4 to 12 blocks away that knocks you back; a raised shield halves the push. Every 8 s | knockback 3 | 0.25 |
| **Launching** | Iron Golem, Hoglin | Hits throw you up | 5 blocks | 0.25 |
| **Famishing** | Husk | Hits give Hunger V | 10 s | 0 |
| **Fatiguing** | Elder Guardian | Players nearby have Mining Fatigue II | 10 blocks | 0.25 |

- **Hailing** throws at the Frostbite's pace: every 1–2 s on Normal, 2–4 s on Easy and 0.75–1.5 s on Hard, with a ranged mob's vanilla aim. It doesn't share the 3 s wait with the other attacks and never blocks them, and it goes on while the mob walks. Armor and shields work against it (`HailingGoal`).
- **Wind-ups** match the vanilla mob's sounds and particles. Fanged, Vexing and Illusory cast for 1 s like an illager: the mob stands still with the spell's colored swirls at its sides, and a stun stops the spell. Gusting inhales for 0.75 s first, Ramming lowers the head, Launching sounds like an Iron Golem's hit, and Fatiguing shows the Elder Guardian's ghost, at most once a minute per player. Raised arms, the Warden's glowing chest and the Breeze's spin are drawn only on those mobs.
- **Summoner** calls 3 copies of the mob, once, when hurt below half health, with the Evoker's summoning sound. Unlike decoys they are real: 70% size, half the health and half the damage, no modifiers, no loot and no XP. They never pick up gear. The value is how many come.
- **Berserking** adds speed and damage evenly as health drops, up to 50% at no health, with angry sparks below half. **Executing** deals 50% more to players below half health.
- **Marking** makes the target glow for `mark_seconds` (10); every mob, the one that left the mark too, deals 25% more to it from the next hit on. **Shieldbreaking** puts a shield that blocks the mob out of use for 5 s, as an axe does.
- **Slamming** leaps from 3 to 12 blocks away, every 10 s, onto the spot where the target stood. A ring of sparks marks the spot for the 1.4 s in the air. The mob's own hit, and a push, for every player within 3 blocks. A wall or a stun stops it, and it takes no fall damage.
- **Hooking** draws a white line to a target 4 to 12 blocks away for 0.75 s, every 10 s, then pulls it close. Getting out of sight stops it. A vanilla client only draws a fishing line from a player, so the line is particles.
- **Howling** roars every 30 s, and every monster within 32 blocks that isn't fighting yet goes for the mob's target, except bosses.
- **Scorching** leaves a trail of flames in a fight. Each spot burns 4 s and sets players on fire for 3 s. No fire blocks, so nothing burns down.
- Slamming, Hooking and Howling share the 3 s wait with the borrowed attacks.
- **Not borrowed:** the Guardian's laser, because a vanilla client only draws the beam from a real Guardian; the Ravager's roar; and what other modifiers already do (Wither skulls and fireballs: Withering and Bombardier; the Illusioner's Blindness: Blinding; poison bites and arrows: Venomous; the Guardian's spikes: Thorned).
- **Stunning** puts its target in the state a Ravager falls into when a shield blocks it: it stands still with the Ravager's sound and gray swirls, and a mob's head hangs and sways. There is no roar at the end. A stun lasts 1 s on mobs and 0.75 s on players, who also can't attack, mine or use items; then mobs are immune for 3 s and players for 5 s (`combat.json`). A stunned creeper stops its fuse. Bosses and Unstoppable mobs can't be stunned.
- **On-death modifiers** (Oozing, Infested, Volatile and the like) only go off when a player, their arrow or their pet killed the mob, so mob farms can't trigger them.

### Nameplates

Uncommon and rarer mobs have a nameplate. It shows the modifiers, then the mob's name, on one line, using the mob's normal custom name:

> Fiery Ethereal **Zombie**

- Common mobs have no nameplate. The Killer Bunny always keeps vanilla's name.
- The modifiers are white; "Zombie" uses the mob's rarity color. A modifier the mob's kind always has (a blaze's Fiery) isn't listed.
- Uncommon and rarer mobs give off big dust particles in their rarity color, seen from 32 blocks: a faint mote for Uncommon, an aura for Rare, a denser one for Epic, and for Legendary an orange ring at its feet with rising sparks.
- The modifier names shown must match the modifiers actually applied. Up to four are all named; with more, the first three are, and the rest are counted: Fiery Brutal Hasted +3 **Zombie**. Boss bars and death messages use the same name.
- A vanilla nameplate can only show one line. A second line would need an extra text-display entity riding every mob, so it is not used.
- Legendary mobs have a generated name instead of their mob name (section 5), and a boss bar.
- `/primordial inspect` on a mob you look at lists its rarity, the danger where it stands, and each modifier with its value and description.

---

## 5. Danger

There are no mob levels. How dangerous an area is depends on how far it is from world spawn and how much time players have spent there. Vanilla's regional difficulty follows the same value, so there is one difficulty system.

### Settled and wild chunks

Unsettled land gets wilder with its distance from world spawn. Vanilla also records for every chunk how long players have spent near it (its *inhabited time*) and saves it with the world. Vanilla's own regional difficulty rises with it; Primordial reads it the other way round: the more time players spend in a chunk, the **safer** it gets.

```
settled = min(1, settled hours / settle_hours)           settle_hours default 10
wild    = gradient_start_danger + (1 − gradient_start_danger)
          × min(1, blocks past the spawn area / gradient_blocks)      defaults 0.2 and 2420
danger  = max(dimension floor, wild × (1 − settled) ^ settle_curve)
```

- **Distance.** A chunk nobody has visited is as dangerous as its distance makes it:

| Blocks from world spawn | Danger | What starts there |
|---|---:|---|
| up to 80 | 0 | only Common mobs |
| just past 80 | 0.20 | Uncommon and stronger mobs |
| 240 | 0.25 | the Killer Bunny, Vindicators in patrols |
| 990 | 0.50 | Evokers and Ravagers in patrols |
| 1,750 | 0.75 | Illusioners in patrols |
| 2,200 | 0.90 | Legendary mobs |
| 2,500 and more | 1 | everything at full odds |

- After `settle_hours` of play nearby, a chunk is fully settled. In the Overworld that is danger 0: only Common mobs.
- **Abandoned land turns wild again.** While no player is near, a chunk loses settled hours evenly: a fully settled one is as wild as its distance makes it after `abandon_hours` (default 96), a half-settled one after half that. Someone returning settles it again from what's left. Hours are counted like settling's, in time the server runs. A chunk's settled hours are recorded with it every 10 minutes of play there.
- **Spawn area.** Chunks within `spawn_safe_radius_chunks` (default 5) of world spawn are always fully settled, whatever their inhabited time: no modified mobs at all.
- **Nether and End** never fully settle. Their danger has a floor (`nether_danger_floor` 0.5, `end_danger_floor` 0.75). A Nether block counts as 8, as with portals, so a portal leads to land about as wild as where it stands: the floor up to about 123 blocks from below world spawn, danger 1 from 313. The End has no gradient: it is danger 1 everywhere until settled.

### Vanilla's regional difficulty

Vanilla scales some things by a chunk's regional difficulty (RD) and clamped regional difficulty (CRD): how often zombies and skeletons wear armor, carry enchanted gear or pick up loot, bigger slimes, spider effects on Hard, door-breaking and reinforcing zombies, skeleton horse traps, and patrol sizes. In vanilla it rises with the world's age and the chunk's inhabited time. Primordial puts danger in place of both and leaves vanilla's formula alone otherwise:

| World difficulty | RD at danger 0 | RD at danger 1, new moon to full moon | CRD at danger 0 → 1 |
|---|---:|---:|---:|
| Easy | 0.75 | 1.38–1.5 | 0 → 0 |
| Normal | 1.5 | 3.5–4 | 0 → 0.75–1 |
| Hard | 2.25 | 6–6.75 | 0.13 → 1 |

- The world's difficulty setting and the moon stay multipliers on vanilla's part. They don't change danger, so rarity, modifiers and the sidebar color mean the same on every setting and night. The moon adds nothing at danger 0.
- The world's age no longer matters: going further out raises the difficulty, waiting doesn't.
- Raid waves go by the world's difficulty alone, as in vanilla; raiders' enchanted gear follows danger.
- With the danger system off, regional difficulty is vanilla's.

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

- Every mob that can deal damage to a player can roll a rarity: hostile and neutral mobs. The bosses are always Legendary (see below). Harmless neutral mobs (Bee, Llama, Dolphin, Panda, Pufferfish), Iron Golems, Polar Bears, Goats, Silverfish and Endermites stay Common, without modifiers (`primordial:always_common` tag); ones from before lose theirs when they load.
- Only **natural spawns** roll. Mobs from spawners and trial spawners, spawn eggs, breeding, commands and conversions (a zombie villager cured, a pig struck by lightning) never do; a converting mob keeps the rarity it had. The pieces of a split slime or magma cube are Common, so one Legendary gives one prize.
- Rarity is rolled once and stored on the mob, so reloading a chunk or restarting the server never rerolls it.
- **Pillager patrols** bring every kind of illager (Patrols sheet, `patrols.json` and `patrol_members.json`). The captain is a Pillager as in vanilla; each member after it is drawn by weight among the illagers the patrol's danger and size allow: only Pillagers in settled land, Vindicators from danger 0.25, Evokers and Ravagers from 0.5 and Illusioners from 0.75, with at most one Ravager, one spellcaster (Evoker or Illusioner) and two heavy members. A Ravager is ridden by a Pillager or Vindicator from its patrol, and patrol Evokers drop their Totem of Undying 25% of the time. The size is vanilla's formula on the regional difficulty above, so patrols grow with the danger and the world's difficulty. Patrol members roll a rarity like natural spawns; raids keep vanilla's waves.
- **The Killer Bunny.** A rabbit spawning naturally where danger is at least 25% turns into vanilla's Killer Bunny 1% of the time (`world.json`), and rolls rarity and modifiers from its own column.
- **Wither Skeleton archers.** 2% of Wither Skeletons spawn with a bow instead of the stone sword (`wither_skeleton_bow_chance`, `world.json`), from spawners too. As in vanilla their arrows burn for 5 seconds, and like their sword hits the arrows carry Withering. Archers roll ranged modifiers, such as Sharpshooter, Rapid and Volley, from their own column. An archer with Summoner calls archers. The bow is plain and drops like any mob's weapon.
- **Skeletons with swords.** 2% of Skeletons (not Strays, Bogged or Parched) spawn with an iron sword instead of the bow, as some zombies do in vanilla (`skeleton_sword_chance`, `world.json`), from spawners too, and vanilla's own AI fights with it. They hit for 7, 10.5 on Hard, and roll modifiers from the Zombie column. One with Summoner calls swordsmen.
- **Rare and stronger mobs never despawn.** Walking away to make them despawn and respawn as a new roll doesn't work.
- **Rare and stronger mobs never pick up gear.** Anything with durability stays on the ground, so a dead player's kit can't arm them. They keep the gear they spawned with. Common and Uncommon mobs pick up gear as in vanilla. Rare piglins ignore golden gear but still take gold ingots, so they barter as usual.

### Health and damage

Common mobs have vanilla health and damage, except that Vindicators and Piglin Brutes hit for 10 with their axes instead of 13 (`damage_vindicator`, `damage_piglin_brute`), 15 on Hard. Without the axe that leaves 2 and 4. Every rarity above is tougher, before modifiers:

| Rarity | Health | At least | Damage |
|---|---:|---:|---:|
| Uncommon | ×1.5 | | ×1.1 |
| Rare | ×2 | 60 | ×1.25 |
| Epic | ×3 | 150 | ×1.5 |
| Legendary | ×6 | 600 | ×1.6 |

The minimum keeps a Legendary zombie as much of a fight for rank X weapons as a Legendary Ravager. Slimes and magma cubes that spawn below size 4 get a share of it by size² (size 2 a quarter, size 1 a sixteenth). A tamed wolf loses it and keeps only the multiplier.

**Damage evens out with rarity** (Mob damage sheet, `damage_targets.json`), so a Legendary Zombie is a threat and a Legendary Vindicator isn't three times worse. Each mob has a target hit: 5 damage per second for melee and 3 for shots, times the seconds between its hits on Hard. Its hits are multiplied by the multiplier above and (target / its own hit) ^ share. Every rarity hits at least 5% harder than the same mob one rarity lower (`damage_min_step`), on every difficulty:

| Rarity | Share |
|---|---:|
| Common | 0% |
| Uncommon | 15% |
| Rare | 30% |
| Epic | 45% |
| Legendary | 60% |

Hits before difficulty, for Common / Uncommon / Rare / Epic / Legendary:

| Mob | Hit |
|---|---|
| Spider | 2 / 2.5 / 3.3 / 4.5 / 5.5 |
| Zombie | 3 / 3.6 / 4.4 / 5.7 / 6.5 |
| Enderman | 7 / 7.4 / 7.9 / 9.0 / 9.5 |
| Wither Skeleton, Piglin with a sword | 8 / 8.4 / 8.8 / 9.7 / 10.2 |
| Vindicator, Piglin Brute | 10 / 10.5 / 11.0 / 11.6 / 12.2 |
| Ravager | 12 / 12.6 / 13.2 / 14.6 / 15.3 |
| Skeleton's arrow | 4 / 4.7 / 5.6 / 7.2 / 8.2 |

The Mob damage sheet lists every mob. A melee hit is compared with the mob's attack damage, so a better weapon still hits harder, but less so on rarer mobs. These keep their own damage and only get the multiplier: explosions (Creepers, Ghasts), magic (Witches, Evokers), Phantoms, Vexes, Shulkers, Breezes, nautiluses and neutral mobs. Bosses get neither.

The Ender Dragon, Wither and Warden are always Legendary, however they appear. They have their own health instead of the multiplier and minimum: the Ender Dragon 350 (vanilla 200), the Wither 525 (300) and the Warden 875 (500). They keep vanilla's damage and their own names, and can still leave: a Warden digs back down. Their modifiers follow the danger where they appear, so one fought in settled land has few and weak ones. Their books don't wait for the region cooldown. The dragon and the Wither never roll Regenerating, since crystals and the Wither itself already heal them, and have less health because they are hard to hit: the dragon flies, takes a quarter of the damage outside its head and neck and ignores arrows while perched, and the Wither flies and ignores arrows below half health.

Modifiers such as Hulking apply on top. Kill XP is ×1.5 for Uncommon, ×3 for Rare, ×6 for Epic and ×10 for Legendary mobs, before area fatigue.

### Legendary mobs

A Legendary mob is a rare hunt: a mob with six modifiers, a boss bar for players within 32 blocks who can see it, and a generated name from two word lists, such as **Gorefang, the Hollow Maw**.

- **Where.** Only in chunks with danger 0.9 or more (`legendary_min_danger`), outside the spawn area. Chance 0.2% at danger 1.
- **Reward.** It always drops a Legendary or Epic enchanted book with at least one enchantment at rank X (section 7).
- **One per region.** A region of 8×8 chunks can produce one Legendary every `legendary_cooldown_days` (default 3) in-game days. The cooldown is saved with the world.
- **A cap on Rare and stronger mobs.** A region holds at most `region_rare_cap` (default 4) living Rare or stronger mobs. Further spawns there roll no higher than Uncommon.
- **Farming doesn't pay.** Every way to farm them is closed: rolls happen once and are stored, Rare and stronger mobs don't despawn, the region cooldown and cap hold, staying in one place settles it, and area fatigue lowers the chances further.

---

## 6. Player health

Players have vanilla health: 20 HP. XP is the vanilla XP bar, earned as in vanilla, but every level costs the same 50 XP (`xp_per_level`). Vanilla asks 7 for the first level, 112 at level 30 and 292 at level 50, so early levels flew by and later ones crawled. Level 30 takes 1,500 XP in all (vanilla 1,395), level 50 takes 2,500 (vanilla 5,345). Dying still drops 7 XP per level, at most 100, which is now two levels' worth. Vital items (+max health) add to it. Ironman players live with half their max health (`ironman_health_mult`).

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
- Mobs drop gear only the vanilla way, from what they wear. 80% of the enchanted gear they spawned with drops with Curse of Sealing (`mob_sealed_chance`, section 14). Gear they picked up always drops, as it was.

### Chest loot

Chests in generated structures can hold an enchanted item or book (`chest_item_chance`, 35%). A chest rolls its loot once, so its rarity follows how dangerous the structure is, not the area: the Chest loot sheet (`chest_danger.json`) gives each structure's chests a danger from 0 to 1. Ancient cities, end cities and bastion treasure are 1, villages 0; the rest lie between. Loot is Uncommon at 0 and Rare more often the higher it is; from 0.9, a quarter is Epic. An entry covers every chest loot table whose id starts with it, the longest match counting; structures not listed use `chest_danger_other` (0.5).

On top of that, chests with danger 0.3 or more (`chest_sealed_min_danger`) have a 10% chance (`chest_sealed_chance`) of a sealed weapon, tool or piece of armor, stronger than a smith's: iron with 15–19 ranks, or from danger 0.9 half the time diamond with 28–34. Shields, elytra, tridents, maces and fishing rods don't come sealed.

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

Insulation and wetness are part of one temperature simulation. The environment sets the outside temperature; insulation and wetness decide what the player feels, and the body follows that. Values come from the Temperature, Biomes, Insulation and Climate check sheets (`temperature.json`, `biomes.json`, `insulation.json`, `heat_sources.json`).

### Temperature model

Temperature is in °C, for both the environment and the player's body. 15 °C is comfortable.

**Environment temperature** is the sum of:

| Factor | Effect |
|---|---|
| Biome | From the biome table below, as on an autumn day. Biomes not in it (modded ones) follow vanilla's base temperature: snowy −40, plains 15, desert 35. Nether biomes have their own values (unlisted ones 30); the End is 0 |
| Season | Winter −10, spring and autumn 0, summer +10, outdoors in the Overworld (section 13) |
| Time of day | Night −5 under the sky; deserts, badlands and other dry hot biomes −15 at night |
| Weather | Rain −2, snowfall −5, thunderstorm −3 |
| Altitude | −0.27 per 8 blocks above Y 100: Jagged Peaks at Y 250 on a winter night is −50 |
| Shelter | With no sky above, in the Overworld, the temperature moves toward 15: a quarter of the way under a roof, and in caves from halfway at Y 40 to all the way at Y 0, so deep caves are always comfortable. Caves and houses are shelter from both cold and heat |
| Heat sources | The warmest lit heat source in reach (`heat_sources.json`) adds its warmth, fading to nothing at its reach, but never warms the outside past 20 °C (`heat_source_max_c`). Where it's already hotter, it adds nothing |
| Water | Standing in water −5, and wetness rises |

Heat sources, warmth and reach in blocks:

| Block | Warmth | Reach |
|---|---:|---:|
| Soul campfire | 20 | 6 |
| Campfire | 16 | 5 |
| Soul fire | 14 | 4 |
| Fire | 12 | 4 |
| Lava (and lava cauldrons) | 11 | 4 |
| Blast furnace | 8 | 3 |
| Furnace, smoker | 6 | 3 |
| Magma block | 4 | 2 |

Campfires and furnaces only count while lit.

**Feels like** is the environment after what you wear and how wet you are. The **body temperature** closes 5% of the gap to it every second (three times as fast in water):

```
insulation = worn insulation points × wetness multiplier

below 15 °C:  feels like = environment + insulation, at most 15
above 15 °C:  feels like = environment + insulation × 0.4 × trap      trap: 0 at 25 °C, rising to 1 at 40 °C
then:         feels like + wetness chill
```

- Each insulation point keeps 1 °C of cold out, up to comfortable: a full leather set (40) keeps a −25 °C night comfortable.
- In heat, insulation traps heat: nothing up to 25 °C, rising to 0.4 °C a point at 40 °C (`env_insulation_heat`). Leather in a summer desert means heat stroke; netherite, chainmail, gold or nothing is right there. Players change clothes for the climate, which is the reason insulation and armor are separate.
- No armor has negative points. The Permeable enchantment takes points away, and below zero each point keeps 1 °C of heat out, down to comfortable.
- The sidebar shows the body temperature, colored by its state, the insulation and the wetness (section 12). `/primordial debug temperature` also shows the outside temperature.

**Biome table** (`biomes.json`, the Biomes sheet), °C on an autumn day in clear weather:

| °C | Biomes |
|---:|---|
| 40 | Nether Wastes, Crimson Forest, Warped Forest, Basalt Deltas |
| 30 | Badlands, Eroded Badlands, Desert, Savanna, Savanna Plateau, Windswept Savanna |
| 28 | Wooded Badlands |
| 22 | Jungle, Bamboo Jungle, Mangrove Swamp, Soul Sand Valley |
| 21 | Warm Ocean, Sparse Jungle |
| 20 | Sulfur Caves, Stony Peaks |
| 18 | Beach |
| 16 | Mushroom Fields, Lukewarm Ocean, Cherry Grove |
| 14 | Plains, Sunflower Plains, Meadow, Flower Forest, Swamp |
| 13 | Dripstone Caves |
| 12 | Lush Caves, Forest |
| 10 | Deep Dark, Dappled Forest, Deep Lukewarm Ocean, Dark Forest, Pale Garden, Birch Forest |
| 9 | Old Growth Birch Forest |
| 8 | River |
| 7 | Ocean |
| 5 | Deep Ocean |
| 2 | Cold Ocean |
| 0 | Deep Cold Ocean, The Void |
| −4 | Stony Shore |
| −5 | Old Growth Pine Taiga, Old Growth Spruce Taiga |
| −8 | Taiga |
| −9 | Windswept Forest |
| −10 | Windswept Hills, Windswept Gravelly Hills |
| −11 | Snowy Beach |
| −15 | Frozen River |
| −18 | Snowy Plains, Frozen Ocean |
| −20 | Deep Frozen Ocean |
| −22 | Ice Caves, Snowy Taiga |
| −24 | Grove |
| −25 | Ice Spikes |
| −27 | Snowy Slopes |
| −30 | Frozen Peaks, Jagged Peaks |

**Rain and snow** follow temperature: a seasonal biome snows in a season whose night is 0 °C or colder (biome + season − 5), and rains otherwise. Only the temperate biomes that have seasonal variants (section 13) change. In winter all of them snow. Cherry Grove (16 °C) is 1 °C too warm by that rule but snows anyway, since groves lie high (mostly Y 95 to 127) beside snowy meadows; taigas, windswept hills and Stony Shore also snow in spring and autumn. Snow melts where it rains.

**Body states.** The names are only used in this document, the config and the code; players see the temperature, and its color changes where the effects do:

| Body temperature | State | Effect |
|---:|---|---|
| −20 °C or colder | Freezing | Vanilla's Freezing effect and its cold damage (section 9); slower movement, mining and attacks; hunger +20% |
| −20 to −15 °C | Frigid | Slower movement (15%) and mining (20%); hunger +20% |
| −15 to 0 °C | Cold | Hunger +10% |
| 0 to 30 °C | Comfortable | None |
| 30 to 41 °C | Warm | Hunger +10% |
| 41 to 45 °C | Hot | Slower movement (15%) and mining (20%); hunger +20%; 5 seconds of Darkness every 20 seconds (`hot_darkness_seconds`, `hot_darkness_interval`) |
| 45 °C or hotter | Overheating | Heat stroke: Blindness, then damage (section 10); slower movement and mining; hunger +20% |

Hunger means the player's own exhaustion from moving, mining and fighting goes up by that share, and the hunger bar shakes meanwhile: vanilla's client shakes it when saturation is 0, so the server reports 0 to the client while the real saturation stays as it is. Frigid and Hot are the warnings; Freezing and Overheating are where damage starts.

### Insulation points

Each worn piece gives **insulation points**, set on the ARMOR REBALANCE sheet (`insulation.json`). One point keeps 1 °C of cold out. Defaults:

| Set | Head / Chest / Legs / Feet | Points | Role |
|---|---|---:|---|
| Leather | 8 / 12 / 11 / 9 | 40 | Needed in the coldest places; heat stroke in the hottest |
| Copper | 4 / 6 / 6 / 4 | 20 | Enough for most cold places; heat stroke in the hottest |
| Iron | 2 / 3 / 3 / 2 | 10 | A little warmth |
| Diamond | 1 / 2 / 2 / 1 | 6 | A little warmth |
| Netherite | 0 / 0 / 0 / 0 | 0 | Best in the heat |
| Chainmail | 0 / 0 / 0 / 0 | 0 | Best in the heat |
| Gold | 0 / 0 / 0 / 0 | 0 | Best in the heat |

A Turtle Shell gives 2 and Elytra 1. The Insulated enchantment adds 1 point per rank (+10 at X) to a piece, so X on all four pieces gives the same 40 as a leather set, at the cost of an enchantment on each. Permeable takes 1 point per rank away, so X on all four pieces keeps up to 40 °C of heat out, never cooling below comfortable; a piece can have one of the two. Each piece's lore shows its total, for example "+12 Insulation".

The goal is that no armor is best everywhere and nobody swaps gear within a region:

- **Coldest** (snowy peaks, ice spikes in winter): leather is needed.
- **Cold** (snowy plains, taiga in winter): copper, or a few leather pieces.
- **Temperate**: anything, in any season.
- **Warm** (jungle in summer) and Soul Sand Valley: anything.
- **Warmest** (desert and savanna in summer, the rest of the Nether): netherite, chainmail, gold or nothing.

Without the right gear, players help themselves: in the cold with campfires, furnaces, a roof and staying dry; in the heat by getting wet and finding a roof.

### Wetness

Wetness is a separate player value, a whole number from 0 to 100. A rate below 1 a second takes a full point that share of the time, so slow drying keeps its average speed. Each second it rises by 10 under water, 4 standing in water, 2 in powder snow and 1 in the rain. The Waterproof enchantment slows that, and speeds up drying.

Wetness weakens insulation and chills the player:

| Wetness | State | Insulation multiplier | Chill |
|---------:|----------|----------------------:|------:|
| 0–5% | Dry | 100% | 0 |
| 5–25% | Damp | 80% | −1 °C |
| 25–50% | Wet | 50% | −3 °C |
| 50–80% | Soaked | 25% | −5 °C |
| 80–100% | Drenched | 0% | −8 °C |

A Drenched player's clothes keep no warmth in, and the wet itself makes them colder than a dry player wearing nothing. In the heat, the chill helps.

### Drying

With nothing wetting them, players dry by 0.08% a second, plus 0.025% for every 10 °C of outside temperature above 0, plus up to 0.7% next to a heat source (the soul campfire's full warmth; weaker sources dry slower). Waterproof speeds it up, by its value on each piece. From Drenched to Dry takes about 20 minutes in the cold, 15 in temperate places, 10 in warm ones, and about 2 minutes next to a soul campfire.

### How it plays out

Where a full set settles, dry, standing outside with no roof or fire (default config, no Insulated or Permeable). The Climate check sheet has the same table for every biome tier:

| Place | Outside | None, chainmail, gold, netherite | Diamond | Iron | Copper | Leather |
|---|---:|---|---|---|---|---|
| Jagged Peaks, Y 250, winter night | −50 °C | −50 °C Freezing | −44 °C Freezing | −40 °C Freezing | −30 °C Freezing | −10 °C Cold |
| Ice Spikes, winter night | −40 °C | −40 °C Freezing | −34 °C Freezing | −30 °C Freezing | −20 °C Freezing | 0 °C Cold |
| Snowy Plains, winter night | −33 °C | −33 °C Freezing | −27 °C Freezing | −23 °C Freezing | −13 °C Cold | 7 °C Comfortable |
| Taiga, winter day | −18 °C | −18 °C Frigid | −12 °C Cold | −8 °C Cold | 2 °C Comfortable | 15 °C Comfortable |
| Plains, winter night | −1 °C | −1 °C Cold | 5 °C Comfortable | 9 °C Comfortable | 15 °C Comfortable | 15 °C Comfortable |
| Forest, autumn day | 12 °C | 12 °C Comfortable | 15 °C Comfortable | 15 °C Comfortable | 15 °C Comfortable | 15 °C Comfortable |
| Soul Sand Valley | 22 °C | 22 °C Comfortable | 22 °C Comfortable | 22 °C Comfortable | 22 °C Comfortable | 22 °C Comfortable |
| Jungle, summer day | 32 °C | 32 °C Warm | 33 °C Warm | 34 °C Warm | 36 °C Warm | 39 °C Warm |
| Desert or Savanna, summer day; the other Nether biomes | 40 °C | 40 °C Warm | 42 °C Hot | 44 °C Hot | 48 °C Overheating | 56 °C Overheating |

---

## 9. Freezing

Primordial uses the vanilla **Freezing** status effect (`minecraft:freezing`, added in 26.4; see the [wiki](https://minecraft.wiki/w/Freezing)). In vanilla it works as if the entity were in powder snow: movement slows to half over 140 ticks (7 seconds), then it takes 1.5 HP of freeze damage every 40 ticks (2 seconds). Being on fire counters it, and undead mobs are immune. Blazes, magma cubes and striders take extra damage from it.

- **A Freezing body gets the effect.** At a body temperature of −20 °C or colder the player has the Freezing effect for as long as they stay there.
- **Insulation decides Freezing, not leather.** Primordial removes the vanilla rule that any leather armor piece cancels the effect. A Freezing hit from a mob lasts less the better the player is insulated: a full leather set's insulation (after wetness) stops it entirely (`freezing_insulation`).
- A Freezing hit (the **Frostbitten** mob modifier) also lowers the victim's body temperature by 10 °C at once, at most once every 5 seconds (`freezing_hit_cooldown`), so the attack actually chills the player rather than only applying a debuff.
- While the Freezing effect is active, the body warms up half as fast (`freezing_slows_warming`).
- Freeze damage to players is scaled by `temperature_damage`.

### Avoiding a feedback loop

1. A Freezing attack causes an immediate temperature drop and applies the Freezing effect.
2. While the effect is active, the body recovers more slowly.
3. The temperature system alone decides whether the player reaches the Freezing state and its lasting cold damage.

---

## 10. Heat stroke

Heat stroke is the hot-side mirror of Freezing, with the same timing. It starts at a body temperature of 45 °C, the Overheating state.

1. Hot climates, weather, nearby heat sources and insulation raise body temperature.
2. When the body reaches 45 °C, the player gets **Blindness** and heat stroke starts building.
3. After **140 ticks (7 seconds)** Overheating, the player also takes damage every **40 ticks (2 seconds)** for as long as they stay there, while Blindness continues.
4. Damage starts at **1.5 HP** per hit at 45 °C and grows to **2 HP** at 50 °C.
5. Heat stroke damage is never higher than fire damage (1 HP per second).
6. While the player is on fire or in lava, heat stroke damage stops completely (section 11), but Blindness and the rising temperature continue.
7. The warning is the sidebar's Temperature line: Hot (41 °C) in orange, with pulses of Darkness, before Overheating in red (section 12).

---

## 11. Temperature damage

One controller handles all temperature damage, so two systems never punish the same exposure.

- If the player is burning or in lava, vanilla fire and lava damage take priority, and heat stroke damage is suppressed.
- Temperature still rises normally while burning, and heat-related effects still apply.
- Once the player stops burning or leaves lava, heat stroke damage resumes if they are still Overheating.
- Cold damage is vanilla's freeze damage from the Freezing effect, so it never stacks with a separate cold damage.
- Temperature affects players in Survival and Adventure. In Creative and Spectator the body temperature and wetness keep changing, but cause no effects, slowness, damage or extra hunger, and count for no temperature advancements or Endure quests.
- Back in Survival at a dangerous temperature, the usual 7 seconds pass before the first damage.

### Starting out

Without gear, a player starting at 15 °C dies in 51 to 103 seconds in the cold places that can kill: at any hour in Snowy Taiga, Ice Spikes and the snowy mountains, at night on Snowy Plains, and in Taiga on winter nights. That is too short to find 24 leather or make a campfire, so:

- **Mild world spawn.** A new world's spawn moves to the nearest land whose biome is 9 to 22 °C in the biome table (`spawn_min_c`, `spawn_max_c`), in Beta and vanilla terrain alike. The search goes 4,000 blocks each way (`spawn_search_blocks`); with no such land it takes the mildest. Existing worlds keep their spawn.
- **New players** aren't affected by temperature for their first 20 minutes of play in Survival or Adventure (`new_player_protection`). The sidebar still shows the body's real temperature.
- **After a death** the body starts at 15 °C and dry, with 5 minutes of the same protection (`respawn_protection`), or what is left of the first 20 if that is longer.
- Protection covers what the body's temperature does. Freezing hits from mobs and powder snow still hurt.

---

## 12. Player HUD

Danger, body temperature, insulation and wetness are shown on the **scoreboard sidebar**, for example:

```
 Primordial
 Danger        35%
 Temperature   3°C
 Insulation    +40°C
 Wetness       Damp
 Season        Winter, day 3/24
```

- The **title** is colored by the danger where the player stands (section 5): green when safe, through yellow, to red in the wild. It is gold when the danger system is off.
- **Danger** is the same danger as a percentage, in the title's color. It is left out when the danger system is off.
- **Temperature** is the body's temperature. Its color is the state: white when Comfortable, darker blues from Cold to Freezing, yellow to red from Warm to Overheating. The outside temperature isn't shown.
- **Insulation** is the worn points after wetness, in °C.
- **Wetness** is the wetness state, white when Dry and a darker blue the wetter.
- **Season** shows the season and day, in the Overworld only.
- The vanilla sidebar shows one objective to everyone, listing every player's score, so each player would see everyone's values. To show each player only their own, the server sends each player their own sidebar through scoreboard packets. Vanilla clients support named lines with custom colored text on the right, so states like "Cold" can be shown instead of raw numbers.
- The sidebar can only show one objective at a time, so this takes it over from vanilla `/scoreboard` and other server-side mods. `/primordial hud` hides or shows it per player.

---

## 13. Seasons

Seasons are the main source of immersion and long-term planning.

### The year

- Four seasons of at least 20 in-game days each. Default: **24 days**, three full moon cycles, so a season always changes on the same moon phase. A year is 96 days, at most 48 hours of play, and less in practice because players sleep through most nights. Season length is configurable, with a minimum of 20.
- A 24-day winter is up to 12 hours of play without outdoor crops, so greenhouses and food storage are essential, not optional.
- The season is shared by the whole server and shown on the scoreboard.
- **Weather.** Rain lasts 0.25 to 1 day (`rain_min_days`, `rain_max_days`) and comes 0.5 to 10 days apart (`clear_min_days`, `clear_max_days`), rarer and shorter than in vanilla (0.5 to 1 and 0.5 to 7.5), since sleeping doesn't end it. These are vanilla days of 20 real minutes, so 5 to 20 minutes of rain and 10 to 200 without. Spring and autumn rain more often: their clear spells are multiplied by `spring_autumn_clear_weather` (0.5), so 0.25 to 5 days. The season also decides whether it rains or snows.

### What changes

| | Spring | Summer | Autumn | Winter |
|---|---|---|---|---|
| Temperature | 0 | +10 | 0 | −10 |
| Crops outdoors | ×1.5 growth | Normal | Normal, +50% harvest | Do not grow |
| Animals | Breed, 25% twins | Breed | Breed | Do not breed |
| Precipitation | More often; rain, snow in taigas | Rain | More often; rain, snow in taigas | Snow in every seasonal biome |
| Mobs | Normal | Normal | Normal | Half of night spawns bring a second monster |

- **Winter is the heart of it.** Crops stop growing outside, nights are cold, and more mobs spawn. Players who stocked food, fuel and warm clothes in autumn are fine; players who did not must improvise. This is the "deliberate" loop: plan, prepare, endure.
- **Greenhouses.** Crops still grow in winter if they have a roof, light and a heat source nearby. This gives players a building project and a reason to understand the temperature model.
- **Day length.** Day and night last `day_minutes` and `night_minutes` real minutes (default 20 and 10; vanilla has 10 each). `/primordial time daylength` and `nightlength` change them in game and save them to `world.json`. Seasonal day length (long summer days, long winter nights) scales them; it is a config option, **off by default**, because long dark nights are more annoying than immersive. Sleeping still skips the night.

### Showing seasons to vanilla clients

Two methods work together.

**1. Seasonal biome variants (main method).** Each temperate biome gets four datapack variants, for example `primordial:forest_spring`, `forest_summer`, `forest_autumn` and `forest_winter`. Datapack biomes are sent to vanilla clients when they join, so no resource pack is needed.

- Each variant sets its own temperature, grass and foliage colors, and precipitation; water and sky stay vanilla's. Clients then show autumn leaves, snowfall instead of rain in winter, and green spring grass. Taigas, windswept hills and Stony Shore get a cooler spring green, halfway to their vanilla color, and swamps get their own murky set (vanilla's swamp grass modifier ignores the biome's grass color, so autumn and winter turn it off). Cherry Groves and Pale Gardens keep vanilla's colors in spring and get their own muted autumn and winter; Dappled Forests stay orange all year and fade under winter snow. Spruce and birch leaves are a fixed color in the vanilla client and never change, nor do cherry and pale oak leaves, which it doesn't tint.
- At a season change, the server swaps each chunk's biome to the new variant, and sends the chunk's new biomes to nearby players; only the biome data is resent, not the blocks. Minecraft stores a biome for every block, so setting them one by one as `/fillbiome` does takes about 8 ms a chunk. Instead, sections of a single biome are swapped whole (about 0.01 ms a chunk), sections mixing biomes go block by block (about 1 ms a chunk if every section is mixed), and chunks without a seasonal biome are neither changed nor resent.
- To avoid a lag spike, loaded chunks are converted a few per tick over a minute or two. Unloaded chunks are not touched: each chunk stores the season it was last converted to, and is updated when it next loads.
- Vanilla uses biome temperature for snow and ice. In winter variants, snowfall places snow layers and freezes water by itself, and the season's temperature offset in the temperature model can come straight from the variant.
- Each variant can have its own mob spawn list, which gives seasonal spawns for free (for example more Strays in winter forests).
- Variants are generated by `tools/generate_season_biomes.py` from the vanilla biome files, for 20 biomes (plains, forests, taigas, swamp, river, windswept hills and their kin, Cherry Grove, Pale Garden, Dappled Forest and Stony Shore). Deserts, oceans, snowy biomes, the Nether and the End stay as they are.

Things to handle:

- F3 and `/locate` show the variant name (`forest_winter`). Commands and the Primordial code should treat all four as the same biome.
- The Adventuring Time advancement and biome tags (used by vanilla for spawns, structures and features) need the variants added, or visiting `forest_winter` will not count as visiting a forest.
- World generation always uses the base biome, so new terrain is unchanged and only the biome label is swapped afterwards.

**2. Snow and thaw (alongside).** The land changes within one downfall, in seasonal biomes only. Every ticking chunk is visited once in 32 ticks on average, many columns at a time, so clients redraw fewer chunks than if single blocks changed all the time (`SeasonalSnow`).

- **Snowfall** covers 99% of the open ground in about 4 minutes, on top of vanilla's own snow. It also freezes open water, all of it rather than from the shore inward. A light level of 10 or more from blocks keeps snow and ice away, as in vanilla.
- **Rain** where the variant is too warm for snow clears 99% of the snow and ice in about a minute. In dry weather they melt 8 times slower.
- **Buried grass.** Snowfall replaces grass, ferns, bushes and leaf litter (block tag `primordial:buried_by_snow`) with 2 layers of snow, and tall grass and large ferns with 3, so the snow is uneven and nothing sticks out. The chunk remembers each plant and the thaw puts it back. Digging out the snow digs out the plant. Grass blocks stay alive under up to 3 layers; vanilla turns them to dirt under more than one. Flowers stay visible.
- **Catching up.** Chunks that were unloaded, or never visited, are brought up to date right before players get them. Where it's too warm for snow, leftover snow and ice melt and buried grass comes back; where it has snowed since the cold began, snow and ice already lie. The world remembers its last downfall of 4 minutes or more and each chunk the last one it is up to date with, so this runs once per chunk after a downfall or 10 minutes into a season, and land a player cleared stays clear until it snows again. It takes under 1 ms for a chunk that changes from bare to white or back.
- Snow and ice placed by players never melt.

An optional resource pack could add more later (custom sounds, seasonal textures), but it is not needed.

---

## 14. Pacing and consequences

### Death

Death works as in vanilla: items and some XP drop where you fell.

**Ironman** is a player's own opt-in, only at level 1 or below: `/primordial ironman` explains it, and `/primordial ironman confirm` within 30 seconds turns it on. An Ironman has half max health; on death all their items are destroyed (armor and offhand included, whatever keepInventory says) and all their XP is lost, none of it dropped, and their name shows dark red behind a skull (💀) so others can tell. The server hears when one falls, and how long that life lasted once it passes an hour (play time, so it survives relogs and restarts). Only an operator can turn it off.

### XP and enchanting

Prices are settings in `enchanting.json`.

**Enchanting table.** The green number is the price: a 30 costs 30 levels, not vanilla's 3. Lapis stays 1 to 3 by row, and an item can be enchanted once. The price buys ranks, 1 per 1.5 levels (`table_levels_per_rank`), give or take 15%. The ranks are split over random enchantments, no more than the row's highest rank on one:

| Row | Price with 15 bookshelves | Ranks on diamond gear | Highest rank |
|---|---:|---:|---:|
| Top | 2–10 | 1–8, average 4 | III |
| Middle | 6–21 | 4–17, average 9 | V |
| Bottom | 30 | 18–24, average 21 | VI |

- Each point of enchantability adds 1% more ranks for the same price (`table_enchantability_bonus`). For 30 levels, gold gear gets about 28 ranks, iron 22, diamond 21 and a book 20.
- Offers change each in-game morning and after enchanting. A table that is open at sunrise keeps its offers until it's closed.
- Vanilla's client says in a row's tooltip that it costs 1 to 3 levels, which a server can't change, so the screen's title says that green is the level cost.

**Anvil.** Only ranks that an item gains cost levels, and there is no prior-work penalty:

| Combining | Levels |
|---|---:|
| Two equal ranks into rank II–V | 1 (`anvil_combine_levels`) |
| Two equal ranks into VI, VII, VIII, IX, X | 5, 10, 15, 20, 25 (`anvil_high_rank_levels` for each rank above V) |
| An enchantment onto gear, from a book or other gear | 1 per rank gained (`anvil_move_levels`) |
| Different enchantments or ranks between books | Free |
| Conflicting, lower or already maxed enchantments | Free |
| Repairs, also two damaged items | Free (`anvil_free_repairs` in `world.json`) |
| Renaming | 1 |

Costs stop at 39, because vanilla's client writes "Too expensive!" from 40 up (`anvil_never_too_expensive`). A combination that would change nothing gives no result, so it can't eat the second item.

**Grindstone.** Its title says "Remove top or bottom enchant". It takes one item and removes one enchantment: the first in the item's list from the top slot, the last from the bottom slot. Two items at once give nothing, so it no longer repairs. It pays vanilla's XP for the enchantment it removes. Curses are skipped and stay. Books work the same way, and a book that loses its last enchantment becomes a plain book. Broken items must be repaired first. Vanilla's client shows its own result, every enchantment gone, until the server's answer arrives.

**Curse of Sealing** (`primordial:sealing_curse`). A sealed item never gains another enchantment or a higher rank:

- The anvil refuses books and enchanted items on it, and refuses it as the second item, so its enchantments can't move to a clean one. Repairs with materials or a plain item, renaming, Mending and the netherite upgrade still work.
- The enchanting table refuses it, as it does any enchanted item, even after the grindstone took every enchantment off.
- The grindstone removes its enchantments but pays no XP, or players could buy sealed gear and grind it for levels.
- Its lore says "Can't gain enchantments" in red. Like other curses it counts toward neither the 8 enchantments nor the rarity.
- It comes only on gear from smiths, mobs and chests (below and section 7), never on books, and never on wolf armor.

The enchanting table and villagers offer Primordial enchantments alongside the ranked copies of vanilla's (section 3). Higher ranks come from books dropped by Rare and stronger mobs, chest loot, and combining in an anvil, up to X.

**Smiths.** Every weapon, tool and piece of armor an armorer, toolsmith or weaponsmith offers is rolled as one of three kinds:

| Kind | Chance | Ranks in all | Price |
|---|---:|---|---|
| Plain | 35% | None | Vanilla's price without enchantments |
| Enchanted | 35% (`smith_enchanted_chance`) | 3–9, each III at most | 5–19 emeralds more, as in vanilla |
| Sealed | 30% (`smith_sealed_chance`) | 12–16, diamond 20–24, each VI at most (`sealed_top_rank`) | 1.5 times an enchanted one's (`sealed_price`), twice the diamonds, sold once per restock |

With `ore_nuggets` iron gear costs three times the emeralds and diamond gear also costs diamonds, whatever its kind. No price passes 64 emeralds. Sealed gear may go above rank III because its enchantments can't leave it.

Other villagers and wandering traders sell enchantments up to rank III (`trade_rank`), or lower where vanilla's top rank is lower (Fire Aspect II, Mending I). A book's price follows its rank, as in vanilla, and offers reroll as in vanilla.

### Durability and broken items

Items are **never destroyed** by running out of durability. At 0 durability an item becomes **Broken** instead, like vanilla Elytra:

- Its name shows a red **[Broken]** tag and its lore says it must be repaired.
- It gives **no benefits** until repaired above 0: armor gives no armor or insulation; weapons hit like a bare hand; tools mine like a bare hand; bows and crossbows cannot shoot; right-clicking with it does nothing (no paths, tilling, stripping, shearing or lighting); and all modifiers are inactive.
- Metal gear can be smelted into a nugget instead, Broken or not: vanilla's recipes, plus shears, flint and steel, shields and crossbows (iron) and brushes (copper).
- It works normally again as soon as repairs (anvil, crafting grid or Mending) bring durability above 0.

This makes gear something to maintain rather than replace. Nobody loses a perfected Legendary to bad luck, but neglect still has a cost: the item stops working when you need it.

### Enchantment ranks

Every enchantment has ranks I to X. Its effect grows evenly with rank, from Rank I to Rank X on the sheet (`item_modifiers.json`, `vanilla_enchants.json`). `/primordial enchantment <name>` shows an enchantment's value at every rank.

---

## 15. Reasons to come back

Ideas that give experienced players new goals, roughly in order of value for effort.

1. **Legendary hunts (built).** Rare, named, with a boss bar and a guaranteed prize. Players roam the wild looking for them.
2. **Perfecting gear.** Ranks up to X and eight enchantments per item make "my perfect boots" a long-term project.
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
| `danger.json` | Distance gradient, settling, abandoned land, spawn area, dimension floors, Rare and stronger mob stats, Legendary rules |
| `player.json` | Ironman health, elytra flight, path speed. An elytra is a building tool, an alternative to scaffolding: `elytra_flight_speed` 0.015 is 3.3 blocks a second forward (walking is 4.3) and 2.3 up. Sprint flying is no faster: the client doubles its flying speed when it sprints, so the server halves the speed it sends |
| `combat.json` | Armor formula, elements, resistances, stuns, Thorned and Vampiric caps |
| `rarity.json` | Modifier counts per tier, rarity chances, item rarity thresholds, reward multipliers |
| `item_modifiers.json` | Every Primordial enchantment: Rank I and X, weight, allowed items |
| `vanilla_enchants.json` | The ranked copies of vanilla enchantments: Rank I and X, weight, on or off, allowed items |
| `mob_modifiers.json` | Every mob modifier: value, weight, lowest danger, allowed mobs |
| `temperature.json` | Temperature model, body states, wetness, Freezing, heat stroke |
| `insulation.json` | Insulation points per wearable item |
| `biomes.json` | Temperature per Overworld and Nether biome |
| `heat_sources.json` | Warmth and reach per heat source block |
| `armor.json` | Armor and durability per armor piece |
| `enchantability.json` | Enchantability per item: bonus ranks from the enchanting table |
| `seasons.json` | Season length, crops, breeding, spawns and rain per season, seasonal day length |
| `loot.json` | Book drops, chest loot, area fatigue, ore nuggets |
| `chest_danger.json` | Danger per structure chest loot table |
| `enchanting.json` | Maximum rank, enchantments per item, highest rank villagers sell |
| `hud.json` | Whether the sidebar shows by default |
| `world.json` | Harvesting, doors, leaves, griefing, phantoms, day and night length, anvil rules, the Killer Bunny, Wither Skeleton archers, tamed wolves, Beta terrain |
| `damage_targets.json` | The hits each mob is evened out toward as it gets rarer |
| `patrols.json`, `patrol_members.json` | Patrol caps and rules; which illagers join, by weight, danger and size |
| `quests.json` | Quest Book price, limit, rarity and rewards |
| `quest_pool.json` | The tasks each profession gives |
| `food.json` | Hunger and saturation per food |
| `brewing.json` | Brewing times, durations, failure chances, Luck |
| `potions.json` | Ingredient, length, strengths and cooldown per potion |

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

- `/primordial reload` reloads config without a restart. Its reply names the changes that only apply after a restart (`world.beta_terrain`, `world.phantom_spawn_weight`, `enchantability.json`, `enchanting.max_rank`, an item modifier's `weight`, `items` or a `min` and `max` that become equal or stop being equal, and a vanilla enchantment's `weight`, `min`, `max` or `wolf_armor` in its `items`), since those are built at start-up.
- Every value is checked against its allowed range when loaded. A bad value logs a clear warning naming the file and key, and falls back to the default instead of crashing the server. A minimum above its maximum, such as `rain_min_days` above `rain_max_days`, puts both back to their defaults.
- At start-up the server warns about any modifier or enchantment id the code uses that the config or registry doesn't have.
- `/primordial config` lists every value the server has overridden.
- `config_version` lets future versions of the mod migrate old files automatically.

### Config editor

A small **web page** to edit config without writing JSON.

- **One HTML file** in the repository (`tools/config-editor/index.html`). It opens in any browser, needs no install and no server, and works offline.
- It reads the same JSON Schemas the mod generates, so every setting the mod adds shows up in the editor automatically, with its description, range and unit.
- Changed values are highlighted, with the default shown next to them and a reset button.
- **Tabs per system** (Danger, Player, Temperature...). The modifier tabs (item, vanilla and mob) show the compatibility grids as checkboxes, like the spreadsheet; insulation, biomes and chest danger are lists of values; armor, heat sources, patrol members and food are tables. `quest_pool.json` is too nested for a table and is edited by hand.
- **Load** an existing `config/primordial` folder (drag and drop) and **export** only the files that differ from the defaults, as a zip, ready to drop into the server.
- Later, the same page could be published as an artifact or GitHub Pages site so server owners can use it without cloning the repo.

An in-game editor (a chest menu opened with `/primordial config`) is possible on vanilla clients but much more work; it can come later if needed.

### Development pipeline

The spreadsheet stays as the developer's design tool and is not shipped. A small script exports its sheets to the built-in default config files, so balance changes are made in one place:

```
modifiers.xlsx  →  tools/export_defaults.py  →  src/main/resources/data/primordial/defaults/*.json
```

After an export, `tools/config-editor/bundle.py` embeds the new schemas in the config editor (run `./gradlew build` first so the game tests write them). `tools/generate_enchantments.py` writes an enchantment file per item modifier, and `tools/generate_advancements.py` and `tools/generate_season_biomes.py` write the advancements and the seasonal biome variants.

---

## 18. World permanence

Primordial permanently changes any world it runs in. Removing the mod from an existing world is not supported, and errors after removal are accepted. Things that would break or be left behind:

- Chunks store seasonal biome variants (`primordial:forest_winter` and so on). Without the mod, those biomes are unknown.
- Items carry Primordial data: rarity and Broken state, and Primordial enchantments.
- Mobs store their rarity and modifiers; player data stores temperature and wetness.
- Snow layers and ice placed by seasons stay where they are. Grass buried under the snow is gone.

Because of this, server owners should **back up the world before installing**. The README and the mod's first-start log message say so.

---

## 19. Advancements

Advancements are the main way new players learn Primordial. Each one teaches one thing: its **description says what to do or what the system means**, and completing it shows the usual toast. The first advancements in each tab are easy and happen naturally in the first hours; later ones become goals and challenges for experienced players.

### How it works on vanilla clients

- Advancements are data files inside the mod (`data/primordial/advancement/...`). The server sends them to players, so they show up in the normal advancements screen as **four new tabs**, with no client mod or resource pack.
- Where a vanilla trigger fits (changing dimension, crafting, killing a mob, an item entering the inventory), it is used directly. Everything else (temperature, insulation, season, rarity) uses an `impossible` criterion that the mod grants from code when the condition is met.
- No rewards; the advancement is the reward.

Frames: **task** (normal), **goal** (rounded, a milestone), **challenge** (spiky, purple toast, for veterans). Hidden advancements are marked; they only show once earned.

### Tab 1: Survival (temperature, seasons, gear)

Root: **Primordial: Survival** · "The world has weather now. Dress for it." · granted on first join · icon Campfire · background Snow.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `survival/chilly` | A Chill in the Air | Let your body temperature drop to 0 °C. Watch the scoreboard. | Body state Cold or colder | task | root |
| `survival/warm_up` | Warm Hands | Warm up from 0 °C or colder next to a campfire, furnace or other heat source | Leave Cold while within 5 blocks of a heat source | task | chilly |
| `survival/frozen` | Frostbite | Get the Freezing effect, from cold or from a Frostbitten mob | Freezing effect applied | task | chilly |
| `survival/warm` | Breaking a Sweat | Let your body temperature rise to 41 °C | Body state Hot or Overheating | task | root |
| `survival/heat_stroke` | Heat Stroke | Overheat until heat stroke blinds you. Shade, water or lighter clothes help | Body at 45 °C or hotter (Overheating) | task | warm |
| `survival/cave_shelter` | Cool Down Below | Shelter underground, where temperature stays mild all year | Go from Hot or Cold to Comfortable while below Y 40 | task | warm |
| `survival/wet` | Caught in the Rain | Get Wet. Wet clothes keep you warm only half as well | Wetness state Wet | task | root |
| `survival/drenched` | Soaked to the Bone | Get Drenched. Soaked-through clothes keep no warmth in, and the wet chills you | Wetness state Drenched | task | wet |
| `survival/dry_off` | Drip Dry | Dry off from Soaked to Dry | Wetness Soaked → Dry within one life | task | drenched |
| `survival/dressed_warm` | Bundled Up | Wear 40 insulation. Leather insulates; most metal armor doesn't | Effective insulation ≥ 40 | goal | wet |
| `survival/best_dressed` | Dressed for the End of the World | Wear 70 insulation. Leather alone gives 40; Insulated adds the rest | Effective insulation ≥ 70 | challenge | dressed_warm |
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
| `treasure/rank_x` | To the Max | Get an enchantment to the highest rank | Enchantment at `max_rank` in inventory | goal | book |
| `treasure/full` | Overloaded | Have as many enchantments on one item as it can hold | Item with `max_enchantments` enchantments, curses not counted, in inventory | challenge | rank_x |
| `treasure/disenchant` | Off the List | Remove an enchantment with a grindstone. The top slot removes the top one, the bottom slot the bottom one | Take an item out of a grindstone's result slot | task | root |

### Tab 4: Brewing

Root: **Primordial: Brewing** · "One ingredient is all it takes. Mostly." · granted with the player's first advancement in this tab · icon Brewing Stand · background Nether Bricks.

| ID | Title | Description | Trigger | Frame | Parent |
|---|---|---|---|---|---|
| `brewing/first` | Simple Recipe | Brew a potion. Most need only water bottles and one ingredient | Take a potion out of a brewing stand | task | root |
| `brewing/longest` | The Long Haul | Brew a potion that lasts as long as possible. Add sugar, then redstone, then glowstone dust | Take out a potion at the last duration step | goal | first |
| `brewing/rank_three` | Full Strength | Brew a rank III potion. Add nether wart, then popped chorus fruit | Take out a potion of rank III | goal | first |
| `brewing/mix` | Two in One | Mix two potions. Put one in the ingredient slot | Take out a potion with two or more effects brewed together | task | first |
| `brewing/mix_three` | Triple Mix | Mix three potions in one bottle. About half of these brews fail | Take out a mix of three | challenge | mix |
| `brewing/blast` | Handle with Care | Be near a brewing stand when it blows up. Mixing potions and skipping steps is risky | Within 8 blocks of a brew's blast | task | first |
| `brewing/strange` | Mystery Drink | Get a Strange Potion from a failed brew. Drink it to find out what it does | Take a Strange Potion out of a brewing stand | task | blast |

### Totals

47 advancements: 4 roots, Survival 17, Frontier 10, Treasure 9, Brewing 7, so each tab stays readable.

### Note on Best Dressed

70 insulation needs full leather (40) plus 30 ranks of Insulated across the four pieces, dry; no other set gets there. Full leather with Insulated X on all four pieces reaches 80, the most there is.

---

## 20. Optional extras

Quality-of-life ideas, parked for now. Revisit after the core systems are built:

- A guide book given on first join, as a reference alongside the advancements (section 19).
- Admin commands to spawn a mob with a given rarity and modifiers. `/primordial debug` already skips seasons, shows a chunk's danger, sets player, mob and item data and rerolls a mob's or item's modifiers; `/primordial inspect` shows a mob's or item's enchantments and modifiers.
- Seasons pause while no players are online.
- A performance check (`/primordial debug`) showing time spent per system each tick.

Chat or action-bar tips and warnings (gear close to Broken, Epic announcements, join greetings) are ruled out: the game gives feedback through the world, sounds, item lore and the sidebar, not text.

---

## 21. Open questions

Open decisions are listed under **Decide** in [updates.md](updates.md). The build history is in [devplan.md](devplan.md).

---

## 22. Wolves

Wolves have no levels. A wolf grows through its armor: wolf armor takes enchantments like player armor, from the enchanting table, an anvil, books and loot, and their effects work on the wolf wearing it.

| Enchantment | On the wolf |
|---|---|
| Vital | More max health |
| Reinforced | More armor |
| Fleet, Brisk | Moves faster |
| Striding | Walks up higher steps without jumping |
| Depth Strider | Swims faster |
| Soul Speed | Faster on soul sand and soul soil |
| Respiration | Longer breath underwater |
| Rallying | Regeneration II below 30% health, then a 60 s cooldown |
| Steadfast | Knocked back less |
| Resilient | Harmful effects end sooner |
| Executing | Stronger bite on targets low on health |
| Crippling, Weakening | The bite slows or weakens |
| Marking | The bite marks its target, which takes more damage from everyone, the owner included |
| Sharpness | Stronger bite |
| Stunning | The bite may stun |
| Frostbitten, Venomous, Withering | The bite starts that element, one per armor |
| Vampiric | Heals a share of the damage it deals |
| Fire, Frost, Poison and Wither Protection | Less damage of that element |
| Melee, Projectile and Blast Protection | More armor against that damage, and less knockback from it |
| Feather Falling | Less fall damage |
| Thorns | Hurts attackers |
| Unbreaking | The armor lasts longer, tool-style |
| Mending | Repairs with XP its owner picks up within 16 blocks, after their own gear |

The Primordial ones are the wolf armor x's on the Item modifiers sheet, the vanilla copies the ones there of Type Vanilla. Enchantments that only make sense for a player are not on it. The armor's name colour shows its rarity like any other item.

Wolf armor works like player armor. In vanilla it takes every hit whole until it breaks; here the wolf takes the damage, cut by its 11 armor points and protections with the same formula as a player's (a 10 damage hit does 4.8). Each hit wears the armor by a quarter of its damage, at least 1 of its 64 durability. Broken armor gives nothing until it is repaired. Wolf armor takes no curses. Left out, because they do little or nothing on a wolf: insulation and wetness enchantments, Surefooted, Springy, Magnetic and the ones for eating, mining, sneaking and flying. Frost Walker is left out because a wolf would freeze ponds and farm water wherever it wanders.

There is no separate dog mob: these are changes to the vanilla wolf once it is tamed. Each has a switch in `world.json`:

- **Keeps up** (`dogs_keep_up`): a tamed wolf that isn't sitting, leashed or riding keeps its chunk loaded while its owner is online, like an ender pearl, so it teleports to them from any distance once they stand somewhere it can. It follows through portals and after a respawn too.
- **Mending on the wolf** (`dog_armor_mending`), as above.

Nothing else protects it: its owner's hits, arrows and explosions hurt it, and so does cactus. It heals only by being fed.

---

## 23. Villager quests

Villagers give quests: actions to do in the world, not items to hand over.

- **Quest Books.** Every villager with a profession sells Quest Books (written books with the green knowledge book icon), 2 of each difficulty per restock. The book rolls its task the moment its buyer carries it: a random task of that profession and difficulty, by each task's chance.
- **One page.** It opens and reads like any written book: the villager asking a favor in their own words (the Book text column, `story`; short, simple sentences, a bit silly, with the odd "Hrrrm"), then the objectives with their trackers, then the reward. A game test checks that every quest fits the page.
- **Lore** is the task and its tracker, then the reward, for example "Slay zombies with melee 3/12" and "75 XP, 8 Emeralds". The name shows the difficulty and profession in the quest's rarity color, such as "Hard Weaponsmith Quest". A done book glows and rings a bell; nothing is written to chat.
- **Turning in.** Right-click a villager of the same profession with a done book in hand. The book is used up for XP and emeralds, with a villager's cheer, the challenge fanfare and a chat message naming the quest and what it paid. That villager also gains experience toward its next level. Any other villager just opens their trades.
- **Abandoning.** A book only exists in its owner's inventory. Dropping it, putting it in any other slot (chests, ender chests, the crafting grid, anvils) deletes it, and so does dying with it. Right-clicking never does: item frames, armor stands, allays, decorated pots, shelves, bookshelves and lecterns refuse it, and so do bundles.
- **Three books at most**, active and done together. Picking a fourth closes the trades, and a chat message says to finish one or drop one.

### Difficulty by villager level

| Difficulty | Task reward | Sold at villager level | Price | Villager experience |
|---|---:|---|---:|---:|
| Easy | 1–2 | 1–4 | 4 | 20 |
| Medium | 3–4 | 3–5 | 8 | 30 |
| Hard | 5–8 | 5 | 12 | 40 |

- A villager offers the hardest difficulty its level sells and the one below it, as two trades, so the buyer picks.
- The buyer's XP level never matters: not for what is offered, which task a book holds, its count or its reward.
- Villagers level at 10, 70, 150 and 250 experience as in vanilla, so about 11 quests take a Novice to Master. Chat says when one levels up.
- Every profession has at least two tasks per difficulty. Easy ones never need the Nether, diamonds or obsidian. A game test checks it.

### Rewards

```
count    = task count × rarity count     (special tasks keep their count)
XP       = 25 × rarity reward × task reward
emeralds = book price × rarity count
```

| Rarity | Chance | Count | Reward |
|---|---:|---:|---:|
| Common | 60% | ×1 | ×1 |
| Uncommon | 25% | ×1.25 | ×2 |
| Rare | 12% | ×1.5 | ×3.5 |
| Epic | 3% | ×2 | ×6 |

The task reward is how hard the task is and how hard it is to cheese:

| Task reward | Kind of task | For example | Common XP | Levels |
|---:|---|---|---:|---:|
| 1 | Done from a full chest | Plant saplings, Craft arrows, Fill composters | 25 | 0.5 |
| 2 | A chore | Mine stone, Catch cod, Shear sheep | 50 | 1 |
| 3–4 | Some effort | Slay zombies with melee, Mine iron ore, Brew potions | 75–100 | 1.5–2 |
| 5 | Hard | Slay guardians, Cure zombie villagers, Clear trial spawners | 125 | 2.5 |
| 6–7 | Very hard | Mine diamond ore, Win a raid, Slay elder guardians | 150–175 | 3–3.5 |
| 8 | Special, always Epic | Slay the Warden | 1200 | 24 |

XP is the reward; emeralds pay the book back, with a tip for rarer quests. Levels all cost the same, so a quest is worth the same number of levels to everyone. Quests stand in for the mob XP farms that area fatigue closed.

### Tasks

The tasks come from the Quests sheet (`quest_pool.json`): 138 of them, 7 to 14 per profession, plus 4 special ones any villager can give. Each task has a type (what counts), targets, a chance, a count, a reward multiplier and the villager's words.

- **Picks.** A task can list several target groups and pick some when the book rolls: "Slay {target}" becomes "Slay pigs". Targets in a group (`+`) all count; choices (`|`) are picked from.
- **Mixed tasks** give a count per choice (`8|6`, a list in `quest_pool.json`) instead of one for all: each picked choice is its own objective, such as 6 zombies and 4 skeletons. 16 tasks do.
- **One verb per kind of task:** Slay for every mob kill ("with melee", "with arrows" where it matters), Mine for blocks, Harvest for crops, Catch for fish, Find for structures, Map for biomes, Craft, Place, Breed.
- **With** narrows what counts: a patrol `captain`, an `untamed` wolf, the `killer` bunny, a `rare`, `epic` or `legendary` mob, only in `winter` or while `raining`, `cold` or `hot` weather for endure tasks, and more by type.
- **Chance.** Each task has its own chance against the others of its profession and difficulty (the Chance column, `chance`; 0 = never), so the hardest of a difficulty are its rarest. The defaults add up to 100, and the Real chance column shows what they come to after a change. A Hard Armorer book is a patrol captain 41% of the time, a warband 35%, a raid 14% and a netherite upgrade 5%.
- **Special tasks** (profession `any`) join every profession's Hard tasks with their own chance: a Legendary monster 2%, the Warden, the Wither and the Ender Dragon 1% each. Always Epic, their count never multiplied.

| Profession | Tasks | For example |
|---|---:|---|
| Armorer | 10 | Smelt iron helmets, Block attacks with a shield, Repair armor at an anvil |
| Butcher | 9 | Slay chickens, Cook raw beef, Slay rabbits |
| Cartographer | 11 | Map the desert, Find a plains village, Find a ruined portal |
| Cleric | 12 | Craft glass bottles, Splash zombies with Healing, Brew potions of strength |
| Farmer | 13 | Harvest wheat, Harvest melon, Use bone meal on crops |
| Fisherman | 14 | Catch cod, Catch junk, Catch tropical fish |
| Fletcher | 7 | Craft arrows, Hit bullseyes, Slay skeletons with arrows |
| Leatherworker | 10 | Breed cows, Tame a wolf, Dye leather armor |
| Librarian | 9 | Enchant gear at a table, Trade with villagers, Place bookshelves |
| Mason | 11 | Mine stone, Place bricks, Cut stone at a stonecutter |
| Shepherd | 9 | Shear white sheep, Breed sheep, Dye sheep |
| Toolsmith | 12 | Mine coal ore, Map the lush caves, Repair tools at an anvil |
| Weaponsmith | 11 | Slay zombies with melee, Land critical hits, Slay pillagers with melee |
| Special (any villager) | 4 | Slay a Legendary monster, Slay the Warden, Slay the Wither |

How each type counts (the Quest types sheet):

| Type | Counts | Used by |
|---|---|---:|
| `smelt` | Items smelted | 2 |
| `summon` | Golems built or mobs summoned | 2 |
| `kill` | Kills | 30 |
| `kill_melee` | Melee kills | 5 |
| `kill_bow` | Bow or crossbow kills | 4 |
| `map` | Biomes visited | 4 |
| `splash` | Mobs hit by a splash potion | 2 |
| `brew` | Potions brewed | 1 |
| `cure` | Zombie villagers cured | 1 |
| `break` | Blocks broken (crops fully grown) | 17 |
| `fish` | Fish or loot category caught | 8 |
| `bucket` | Mobs caught in a bucket | 1 |
| `breed` | Animals bred | 6 |
| `tame` | Animals tamed | 2 |
| `enchant` | Items enchanted at a table | 2 |
| `shear` | Sheep sheared, by color | 2 |
| `visit` | Structures or dimensions entered | 14 |
| `raid` | Raids won | 1 |
| `block` | Attacks blocked with a shield | 2 |
| `destroy` | Entities destroyed | 1 |
| `activate` | Blocks activated | 1 |
| `use` | Items used on blocks | 1 |
| `feed` | Mobs fed | 1 |
| `swim_distance` | Blocks swum | 1 |
| `ride_distance` | Blocks ridden | 2 |
| `reach_y` | Reach a Y level (target = Y) | 1 |
| `kill_bow_distance` | Bow kills from far away | 1 |
| `hit_target` | Target block bullseyes | 1 |
| `place` | Blocks placed | 4 |
| `brush` | Suspicious blocks brushed | 1 |
| `open` | Vaults opened | 1 |
| `trial` | Trial spawner waves cleared | 1 |
| `travel_distance` | Blocks travelled on foot | 2 |
| `critical_hit` | Critical hits | 1 |
| `trade` | Villager trades | 1 |
| `repair` | Items repaired at an anvil | 3 |
| `trim` | Armor trims applied at a smithing table | 1 |
| `smith` | Smithing table upgrades made | 1 |
| `compost` | Items put in a composter | 1 |
| `craft` | Items crafted | 3 |
| `dye` | Items or sheep dyed | 2 |
| `loom` | Banner patterns made at a loom | 1 |
| `stonecut` | Items made at a stonecutter | 1 |
| `endure` | Seconds Comfortable in harsh weather | 2 |

Silk Touch never counts for `break`, so ores and stone can't be placed and mined again; blocks that drop themselves without Silk Touch (logs, sand, netherrack) are left out of the pool for the same reason.

---

## 24. Food

Food is judged by two things. Hunger fills the bar. Saturation keeps it full, and it also heals: with a full hunger bar, vanilla's saturation boost heals 1 HP for every 1.5 saturation, up to 2 HP a second. In a fight, saturation is what counts, so the Food sheet lists the boost of every food. The mod leaves the mechanic itself alone.

Good meals boost by 6 to 10 HP, staples (bread, baked potato, cod) by 4. Food that is quick to eat or easy to make fills more than it heals: cake is eaten a slice per click, and mushroom stew and pumpkin pie are cheap. Beetroot soup restores a bit more than its six beetroots. Food that is weak in vanilla (under 10 hunger and saturation together) never restores less than there. Soups and stews stack to 16 (`soup_stack` in `world.json`). Suspicious stew with Saturation is the strongest food, so only a golden dandelion makes it: the recipes with dandelions and blue orchids are removed, and brown mooshrooms refuse those flowers. Farmers no longer sell it either; shipwreck chests can still have it. Values come from the Food sheet (`food.json`) and apply on the server, so vanilla clients eat as usual. Food restores only hunger and saturation: vanilla's own effects, such as a golden apple's, are unchanged.

"Full stack" is the hunger and saturation of one full slot together.

Every food's tooltip has a row of hunger icons and a gold row of saturation icons, two points an icon, rounded to half an icon. Cake shows one slice and `×7`. The rows are vanilla's own sprites as text, added only to the copy of an item that is sent to clients (`FoodTooltip`): the stacks on the server stay plain, so food stacks as before, and `/primordial reload` updates the rows. The copy also carries our values in its food component, which AppleSkin reads. The creative menu is made by the client, so food there has no rows until it is in the inventory.

| Food | Stack | Vanilla (hunger / saturation) | Primordial | Boost, vanilla (HP) | Boost (HP) | Full stack | Why |
|---|---:|---|---|---:|---:|---:|---|
| Pumpkin pie | 64 | 8 / 4.8 | 8 / 7.2 | 3.2 | 4.8 | 973 | Three ingredients, but easy to farm automatically |
| Cooked porkchop | 64 | 8 / 12.8 | 8 / 9.6 | 8.5 | 6.4 | 1126 | The best plain meat. Pigs only drop porkchops so they are better than alternative meats. |
| Golden carrot | 64 | 6 / 14.4 | 3 / 12 | 9.6 | 8 | 960 | Heals a lot but fills little |
| Steak | 64 | 8 / 12.8 | 6 / 9.6 | 8.5 | 6.4 | 998 | Cows drop Leather along with Raw Beef |
| Cooked mutton | 64 | 6 / 9.6 | 6 / 9.6 | 6.4 | 6.4 | 998 | Sheep drop wool along with Raw Mutton |
| Cooked salmon | 64 | 6 / 9.6 | 6 / 9.6 | 6.4 | 6.4 | 998 | A rarer catch than cod |
| Cooked chicken | 64 | 6 / 7.2 | 6 / 9.6 | 4.8 | 6.4 | 998 | Chicken farms run on their own |
| Cooked rabbit | 64 | 5 / 6 | 6 / 9.6 | 4 | 6.4 | 998 | Rabbits are rarely utilized |
| Enchanted golden apple | 64 | 4 / 9.6 | 5 / 9.6 | 6.4 | 6.4 | 934 | Too rare to be a meal |
| Golden apple | 64 | 4 / 9.6 | 5 / 9.6 | 6.4 | 6.4 | 934 | Costs eight gold ingots; not an everyday meal |
| Cooked cod | 64 | 5 / 6 | 6 / 6 | 4 | 4 | 768 | The most common catch |
| Baked potato | 64 | 5 / 6 | 5 / 6 | 4 | 4 | 704 | Cheap to farm and smelt |
| Bread | 64 | 5 / 6 | 5 / 6 | 4 | 4 | 704 | Three wheat and no smelting |
| Apple | 64 | 4 / 2.4 | 4 / 4.8 | 1.6 | 3.2 | 563 | Falls from trees; a fair early snack, harder to get than crops |
| Suspicious stew (saturation effect) | 16 | 13 / 21.2 | 13 / 21.2 | 14.1 | 14.1 | 547 | The stew and its flower together; the strongest boost; crafted only with a golden dandelion |
| Carrot | 64 | 3 / 3.6 | 3 / 3.6 | 2.4 | 2.4 | 422 | Raw crop |
| Beetroot | 64 | 1 / 1.2 | 1 / 1.2 | 0.8 | 0.8 | 141 | Raw crop; better as soup |
| Potato | 64 | 1 / 0.6 | 2 / 1.2 | 0.4 | 0.8 | 205 | Raw crop; better baked |
| Chorus fruit | 64 | 4 / 2.4 | 4 / 2.4 | 1.6 | 1.6 | 410 | Grows only in the End, but farms well there |
| Rabbit stew | 16 | 10 / 12 | 10 / 14.4 | 8 | 9.6 | 390 | The most work of any food; only 16 fit in a slot |
| Raw porkchop | 64 | 3 / 1.8 | 4 / 1.8 | 1.2 | 1.2 | 371 | Raw meat; better cooked |
| Melon slice | 64 | 2 / 1.2 | 3 / 2.4 | 0.8 | 1.6 | 346 | Melon farms run on their own, little use for melons |
| Spider eye | 64 | 2 / 3.2 | 2 / 3.2 | 2.1 | 2.1 | 333 | Not meant as a meal |
| Raw beef | 64 | 3 / 1.8 | 3 / 1.8 | 1.2 | 1.2 | 307 | Raw meat; better cooked |
| Raw rabbit | 64 | 3 / 1.8 | 3 / 1.8 | 1.2 | 1.2 | 307 | Raw meat; better cooked |
| Raw mutton | 64 | 2 / 1.2 | 3 / 1.8 | 0.8 | 1.2 | 307 | Raw meat; better cooked |
| Rotten flesh | 64 | 4 / 0.8 | 4 / 0.8 | 0.5 | 0.5 | 307 | Zombies drop stacks of it |
| Beetroot soup | 16 | 6 / 7.2 | 8 / 9.6 | 4.8 | 6.4 | 282 | Restores a bit more than its six beetroots; only 16 fit in a slot |
| Mushroom stew | 16 | 6 / 7.2 | 8 / 7.2 | 4.8 | 4.8 | 243 | Easy to make, so it fills more than it heals; only 16 fit in a slot |
| Suspicious stew | 16 | 6 / 7.2 | 6 / 7.2 | 4.8 | 4.8 | 211 | Flower can add 7 hunger and 14 saturation |
| Poisonous potato | 64 | 2 / 1.2 | 2 / 1.2 | 0.8 | 0.8 | 205 | Not meant as a meal |
| Raw chicken | 64 | 2 / 1.2 | 2 / 1.2 | 0.8 | 0.8 | 205 | Raw meat; better cooked |
| Cookie | 64 | 2 / 0.4 | 2 / 1.2 | 0.3 | 0.8 | 205 | One craft makes eight |
| Glow berries | 64 | 2 / 0.4 | 2 / 1.2 | 0.3 | 0.8 | 205 | Grow back on their own |
| Sweet berries | 64 | 2 / 0.4 | 2 / 1.2 | 0.3 | 0.8 | 205 | Grow back on their own |
| Raw cod | 64 | 2 / 0.4 | 2 / 1.2 | 0.3 | 0.8 | 205 | Raw fish; better cooked |
| Raw salmon | 64 | 2 / 0.4 | 2 / 1.2 | 0.3 | 0.8 | 205 | Raw fish; better cooked |
| Tropical fish | 64 | 1 / 0.2 | 2 / 1.2 | 0.1 | 0.8 | 205 | Cannot be cooked |
| Honey bottle | 16 | 6 / 1.2 | 6 / 2 | 0.8 | 1.3 | 128 | Bees do the work, but only 16 fit in a slot |
| Dried kelp | 64 | 1 / 0.6 | 1 / 0.6 | 0.4 | 0.4 | 102 | Kelp farms run on their own |
| Pufferfish | 64 | 1 / 0.2 | 1 / 0.2 | 0.1 | 0.1 | 77 | Not meant as a meal |
| Cake (single slice) | 1 | 2 / 0.4 | 5 / 3 | 0.3 | 2 | 56 | Eaten in one click, so it fills more than it heals; one cake fills a slot |
| Cake (all slices together) |  | 14 / 2.8 | 35 / 21 | 1.9 | 14 |  | Seven slices |

---

## 25. Brewing

Vanilla potions are slow to make, short and one per slot, so few players use them. Here one ingredient in water bottles makes a rank I potion, and further steps make it longer or stronger. Values come from the Brewing rows on Settings (`brewing.json`) and the Potions sheet (`potions.json`). Everything runs on the server with vanilla's own effects; no resource pack.

| Potion | Ingredient | Brewed from | Length | Ranks I / II / III | Cooldown |
|---|---|---|---|---|---:|
| Swiftness | Sugar | Water | Long | 20% / 30% / 40% faster |  |
| Strength | Blaze powder | Water | Long | 10% / 20% / 30% more melee damage |  |
| Leaping | Rabbit hide | Water | Long | 0.6, 1.3 and 2 blocks higher, set by the game |  |
| Regeneration | Ghast tear | Water | Short | 0.4 / 0.8 / 1.2 health per second |  |
| Healing | Glistering melon slice | Water | Instant | 4 / 8 / 12 health | 20 s |
| Turtle master | Turtle helmet | Water | Short | 60% less damage; as slow as Slowness III, II and I | 60 s |
| Harming | Fermented spider eye | Healing or Poison | Instant | 6 / 12 / 18 damage | 2 s |
| Poison | Spider eye | Water | Short | 0.8 / 1.7 / 2.5 damage per second |  |
| Slowness | Fermented spider eye | Swiftness or Leaping | Short | 20% / 40% / 60% slower |  |
| Weakness | Fermented spider eye | Water | Short | 20% / 35% / 50% less melee damage |  |
| Luck | Rabbit foot | Water | Long | Luck 1, 2 and 3 |  |
| Bad luck | Fermented spider eye | Luck | Short | Luck -1, -2 and -3 |  |
| Haste | Echo shard | Water | Short | 20% / 30% / 40% faster mining |  |
| Absorption | Golden apple | Water | Long | 4 / 8 / 12 extra health | 60 s |
| Saturation | Golden dandelion | Water | Long | 2 / 4 / 6 hunger per minute |  |
| Dolphins grace | Nautilus shell | Water | Long | No ranks |  |
| Night vision | Golden carrot | Water | Long | No ranks |  |
| Invisibility | Fermented spider eye | Night vision | Long | No ranks |  |
| Water breathing | Pufferfish | Water | Long | No ranks |  |
| Fire resistance | Magma cream | Water | Long | No ranks |  |
| Slow falling | Phantom membrane | Water | Long | No ranks |  |
| Wind charged | Breeze rod | Water | Short | No ranks |  |
| Weaving | Cobweb | Water | Short | No ranks |  |
| Oozing | Slime block | Water | Short | No ranks |  |
| Infested | Stone | Water | Short | No ranks |  |
| Freezing | Ice ball | Water | Short | No ranks |  |

The strengths are set on the effects themselves (`EffectStrengths`), so beacons, golden apples, mobs and enchantments share these strengths. Vanilla's own Strength and Weakness I are closest to rank III, so mobs and enchantments that give them use that; a full beacon's Speed, Haste and Strength II are rank III as well. Haste no longer speeds up attacks. Poison never hits more often than every 12 ticks, as hurt players can't take damage more often, and deals more per hit instead.

### Steps

| Step | Long | Short | Ingredient |
|---|---:|---:|---|
| 0 | 4 min | 0:30 | |
| 1 | 8 min | 1:00 | Sugar |
| 2 | 16 min | 2:00 | Redstone |
| 3 | 32 min | 4:00 | Glowstone dust |

Nether wart makes rank II and popped chorus fruit rank III. Gunpowder and dragon's breath work as in vanilla, on mixes too. The stand takes 60 s without fuel and 6 s with blaze powder, which lasts 20 brews. Potions and water bottles stack to 16. Potions from loot, witches, piglins and traders become the closest of ours, so they stack with brewed ones.

### Lasting splashes

These last until undone, within the usual splash range and at any distance in it.

- **Silence:** a feather in a drinkable or splash water bottle. The splash mutes every mob it reaches (vanilla's `Silent`), with a puff of smoke; a splash water bottle undoes it, with notes. Vanilla has no effect for it and a new one would keep vanilla clients out, so the bottle is only marked: no duration, ranks, mixing or lingering version, and drinking it does nothing.
- **Invisibility:** any splash potion with it, mixes too, makes armor stands and item frames invisible until they are broken. Worn armor and framed items stay visible. Vanilla's invisible armor stands can't be broken; ones hidden by a potion can (tag `primordial.hidden`), those from commands still can't.

### Unstable brews

| Brew | Chance to fail |
|---|---:|
| One rank or duration step skipped | 20% |
| Two steps skipped | 50% |
| Mix with two effects | 20% |
| Mix with three effects | 50% |
| Mix with four or more | 100% |
| Drinkable, splash and lingering potions together | 100%, always the blast |

- **Mixing:** a finished potion in the ingredient slot adds its effects to all three bottles, each with its own rank and duration. Potions that share an effect don't mix, and neither do Healing and Harming. A mix can't be upgraded and has its parts' longest cooldown.
- Blaze powder and each level of Luck take off 5 points, each level of Bad Luck adds 5; 100% stays 100%. The Luck is that of the player who has the stand open when the brew starts.
- A brew that can fail bubbles and crackles roughly from its start, about once a second. One that can't, also thanks to blaze powder and Luck, sounds and ends like any other.
- One roll decides for all three bottles. A sharp hiss starts the last 2 seconds, which smoke whether it fails or not, and the ingredient is gone by then. Bottles taken out in time stay as they were.
- **Success:** the level-up chime, with sparks and swirls in the potion's color.
- **Poison cloud** (50% of failures): the bottles are lost; Poison II within 3 blocks for 10 s.
- **Blast** (30%): the bottles are lost, up to 6 damage within 3 blocks, Bad Luck for 10 minutes for players it hurts. The stand drops; no other block breaks.
- **Strange Potions** (20%): each bottle gets a random effect and rank that shows once drunk, some of them without a recipe. A witch cackles.

### Luck

Per level, on top of vanilla's fishing: 5% chance that a mob you kill, a chest, a vault or a brushed block rolls its loot twice, our books and gear included; 5% more ranks from the enchanting table for the same price; 5 points less chance to fail a brew. Bad Luck does the opposite for enchanting and brewing, and gives mobs a 5% chance per level to drop nothing. Mob rarity isn't affected.

### Clerics

A Cleric sells everything of its level, so its trades cover most ingredients (`data/minecraft/villager_trade/cleric`). It buys what it does in vanilla.

| Level | Sells (emeralds) |
|---|---|
| Novice | 3 glass bottles (1), 2 gunpowder (1), spider eye (1) |
| Apprentice | 2 redstone (1), rabbit hide (1), fermented spider eye (2) |
| Journeyman | Nether wart (2), glistering melon (3), golden carrot (3) |
| Expert | Glowstone (4), pufferfish (3), phantom membrane (4), nautilus shell (5) |
| Master | Magma cream (6), ghast tear (10), dragon's breath (8, 2 per restock), bottle o' enchanting (3) |

Blaze powder, rabbit's feet, echo shards and popped chorus fruit aren't sold, so the Nether, the deep dark and the End still matter.

---

## 26. Terrain

The Overworld has the hills and caves of Beta 1.7.3 above Y 0 and today's caves, ores and deepslate below, with every current biome and structure (`beta_terrain` in `world.json`, on by default). The Nether and the End are untouched: the Nether's shape still is Beta's.

- **Which worlds.** Worlds made with the mod installed. A world that already existed keeps its terrain, whatever the setting. Large Biomes, Amplified, flat and custom worlds are left alone.
- **Turning it on or off** applies after a restart, to new chunks only. They won't line up with the old ones; the server log says so once.
- **Shape.** The formula is Beta's, with Beta's order of random numbers, so a seed gives the land it gave in Beta: compared with the Beta 1.7.3 client over 5 seeds and 1,280 chunks, 99.99% of blocks are the same. The deepened sea floor is the exception, and water, biomes, trees and the exact spots of caves differ. About two thirds is land, half of it below Y 70, and nothing reaches Y 128, which leaves the rest of the height for building. Sea level is today's Y 63, one lower than Beta's. The floor of large seas slopes down to about Y 30, much deeper than Beta's, for ocean structures (`DeepSea`). The land, the coasts and small water keep Beta's shape.
- **Caves.** Beta's caves run from the surface down to Y 0. Today's caves, with their biomes, water and lava, close between Y 24 and Y 8.
- **Biomes** come from vanilla's own table and climate. Primordial only tells it how high, how hilly and how far from the sea the land is (`BiomeShape`): oceans lie in large seas, beaches on the shore, plateaus and windswept hills on high ground, slopes and peaks on the highest. Beta had no rivers, so small water gets the river biome, or frozen river in the cold.
- **Oceans** need a sea about 600 blocks wide or more (`SeaSize`). Bays next to it count too, but lakes, straits and small seas don't. Oceans cover about 12% of the world, and one is usually within 500 blocks of the middle of the world. Warm oceans, with coral, can be over 4,000 blocks away.
- **Mushroom Fields** cover whole islands in large seas (`MushroomIsland`), with more than about 24 blocks of water between them and other land. They never share land with another biome. The nearest is usually 1,500 to 4,500 blocks from the middle of the world.
- **Structures** on land generate about as often as in vanilla. Ocean Monuments, shipwrecks and ocean ruins are about half as common or less, because there is less ocean. An Ocean Monument moves up to 5 chunks to find room, and only generates where the sea floor is at least 16 blocks below the surface all around it.
- **Speed.** New chunks take as long as vanilla's.

Without the mod, a world opens with vanilla terrain in new chunks.
