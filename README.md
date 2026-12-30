<p align="center"><img src="logo.png" alt="Primordial" width="360"></p>

# Primordial

Winter stops your crops. The far wild hides monsters with names and boss bars. The land you live in slowly becomes safe. And a long list of small vanilla annoyances is gone.

Primordial is a server-side Fabric mod for Minecraft 26.4. **Players join with a plain vanilla client**: no client mod, no resource pack.

**[Wiki](https://github.com/obujekuto/primordial/wiki)** · [Install](#install) · [Configuration](https://github.com/obujekuto/primordial/wiki/Configuration) · [Commands](https://github.com/obujekuto/primordial/wiki/Commands)

## Features

### World

- **[Seasons](https://github.com/obujekuto/primordial/wiki/Seasons).** Four seasons of 24 days change the colors, the weather and the farming of 20 biomes. Snow turns the land white in winter, and outdoor crops stop unless you build a greenhouse.
- **[Temperature](https://github.com/obujekuto/primordial/wiki/Temperature).** Every biome is warm or cold, and your body follows. Leather keeps you warm, netherite does not, and wet clothes barely help.
- **[Danger](https://github.com/obujekuto/primordial/wiki/Danger).** The wild gets more dangerous up to 1,000 blocks from spawn. Living somewhere makes it safe, and leaving lets the wild take it back.

### Mobs

- **[Rarity](https://github.com/obujekuto/primordial/wiki/Rarity).** Monsters can be Common, Uncommon, Rare, Epic or Legendary, with up to six of [60 modifiers](https://github.com/obujekuto/primordial/wiki/Mob-modifiers). They blink, summon copies, call lightning or borrow the Warden's sonic boom.
- **[Legendary mobs](https://github.com/obujekuto/primordial/wiki/Legendary-mobs)** have a boss bar and a name of their own, like **Gorefang, the Hollow Maw**, and always drop a book with a rank X enchantment.
- **[Dogs](https://github.com/obujekuto/primordial/wiki/Wolves)** follow you anywhere, through portals too, and wear enchanted armor.

### Items

- **[Enchantments](https://github.com/obujekuto/primordial/wiki/Enchantments).** 116 of them, 77 new, most with ten ranks. Fell whole trees, mine whole veins, see in the dark or grapple with a fishing rod.
- **[Enchanting](https://github.com/obujekuto/primordial/wiki/Enchanting).** The green number is the price in levels, and paying more gets you more. Every level costs the same 50 XP.
- **[Elements](https://github.com/obujekuto/primordial/wiki/Elements).** Fire, frost, poison and wither damage, on mobs and on your weapons.
- **[Brewing](https://github.com/obujekuto/primordial/wiki/Brewing).** One-step potions that last up to 32 minutes and stack to 16. Mix them for more effects, at the risk of an explosion.
- **[Gear](https://github.com/obujekuto/primordial/wiki/Gear).** Items never break for good, repairs are free, and an elytra flies like creative mode.
- **[Food](https://github.com/obujekuto/primordial/wiki/Food) and [crafting](https://github.com/obujekuto/primordial/wiki/Crafting).** Cooking pays off, soups and stews stack to 8, and metal is worth more.

### Players

- **[Villager quests](https://github.com/obujekuto/primordial/wiki/Quests).** 142 tasks, all things to do instead of items to hand in.
- **[Ironman](https://github.com/obujekuto/primordial/wiki/Ironman).** An opt-in hardcore mode: half health, a dark red name with a 💀, and all items and XP destroyed on death.
- **[Advancements](https://github.com/obujekuto/primordial/wiki/Advancements).** 38 of them teach each system as you meet it.

Double doors, one-click harvests, instant leaf decay and more are under [World changes](https://github.com/obujekuto/primordial/wiki/World-changes).

## Install

1. **Back up your world.** Primordial [changes it for good](https://github.com/obujekuto/primordial/wiki/Installation#world-permanence), and removing the mod later is not supported.
2. Install [Fabric Loader](https://fabricmc.net/use/server/) 0.20.1 or newer for Minecraft 26.4, on Java 25.
3. Put [Fabric API](https://modrinth.com/mod/fabric-api) and `primordial-1.0.0.jar` in the server's `mods` folder.
4. Start the server. Primordial writes its config to `config/primordial/`.

Almost everything can be tuned there, and danger, temperature, seasons and loot can each be switched off. See [Configuration](https://github.com/obujekuto/primordial/wiki/Configuration), or open the offline [config editor](tools/config-editor/index.html) in a browser.

Primordial replaces other scoreboard sidebars, and map mods see its seasonal biomes under their own IDs. See [Compatibility](https://github.com/obujekuto/primordial/wiki/Installation#compatibility).

## Building from source

- `./gradlew build` builds the jar into `build/libs/` and runs the unit and game tests.
- Balance values live in `modifiers.xlsx`. `python tools/export_defaults.py` exports them to the built-in config in `src/main/resources/data/primordial/defaults/`; then `./gradlew build` (the game tests write the schemas) and `python tools/config-editor/bundle.py` so the editor's schemas match.
- `python tools/generate_enchantments.py` writes an enchantment for each item modifier; run it after adding or renaming one.
- `python tools/generate_advancements.py` and `python tools/generate_season_biomes.py` write the advancement (recipe book unlocks included) and seasonal biome data files.
- [`coredoc.md`](coredoc.md) is the full design document.
