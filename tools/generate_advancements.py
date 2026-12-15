"""Writes the three Primordial advancement tabs (coredoc section 19) and their chat tips.

Each row: id, title, description, icon item, frame, parent, hidden, trigger, tip. A trigger of None is an
`impossible` criterion that the mod grants from code (obujekuto.primordial.advancement.Advancements).
Run after editing the table:

    python tools/generate_advancements.py
"""
import json
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
OUT = ROOT / "data/primordial/advancement"
TIPS = ROOT / "data/primordial/advancement_tips.json"

TICK = {"trigger": "minecraft:tick"}
# full_year has one criterion per season, granted from code while the player is online in it
SEASONS = ["spring", "summer", "autumn", "winter"]

TABS = {
    "survival": ("Primordial: Survival", "The world has weather now. Dress for it.", "campfire", "minecraft:block/snow", TICK),
    "frontier": ("Primordial: Frontier", "The further you go, the harder it gets.", "compass", "minecraft:block/stone", TICK),
    "treasure": ("Primordial: Treasure", "Every item has a story.", "amethyst_shard", "minecraft:block/amethyst_block", None),
}

ROWS = [
    # Survival
    ("survival/chilly", "A Chill in the Air", "Feel your body temperature drop to Chilly. Watch the scoreboard", "snowball", "task", "survival/root", False, None,
     "Insulation slows how fast your body follows the cold. Leather insulates best."),
    ("survival/warm_up", "Warm Hands", "Warm up from Cold next to a campfire, furnace or other heat source", "campfire", "task", "survival/chilly", False, None,
     "Heat sources warm you within 5 blocks, more the closer you stand."),
    ("survival/frozen", "Frostbite", "Get the Freezing effect, from cold or from a Freezing mob", "powder_snow_bucket", "task", "survival/chilly", False, None,
     "Better insulation makes Freezing wear off sooner. Being on fire ends it."),
    ("survival/warm", "Breaking a Sweat", "Feel your body temperature rise to Hot", "blaze_powder", "task", "survival/root", False, None,
     "Insulation also traps heat. Take warm clothes off in hot places."),
    ("survival/heat_stroke", "Heat Stroke", "Overheat until heat stroke blinds you. Shade, water or lighter clothes help", "magma_block", "task", "survival/warm", False, None,
     "Heat stroke hurts every 2 seconds until you cool down. Water and caves cool fastest."),
    ("survival/cave_shelter", "Cool Down Below", "Shelter underground, where temperature stays mild all year", "stone", "task", "survival/warm", False, None,
     "Below Y 40 the temperature moves halfway toward comfortable."),
    ("survival/wet", "Caught in the Rain", "Get Wet. Wet clothes keep you warm only half as well", "water_bucket", "task", "survival/root", False, None,
     "Rain, swimming and powder snow make you wet. A fire dries you fastest."),
    ("survival/drenched", "Soaked to the Bone", "Get Drenched. Now your clothes make you colder", "kelp", "task", "survival/wet", False, None,
     "Drenched clothes make you lose heat faster than wearing nothing."),
    ("survival/dry_off", "Drip Dry", "Dry off from Soaked to Dry", "sponge", "task", "survival/drenched", False, None,
     "Quick-drying gear dries faster, and Waterproof gear gets wet slower."),
    ("survival/dressed_warm", "Bundled Up", "Reach High insulation (60%). Leather insulates; most metal armor doesn't", "leather_chestplate", "goal", "survival/wet", False, None,
     "The Insulated modifier adds points on top of the armor's own."),
    ("survival/best_dressed", "Dressed for the End of the World", "Reach Best insulation (80%)", "netherite_chestplate", "challenge", "survival/dressed_warm", False, None,
     "Only high-level Insulated leather gets this far."),
    ("survival/season_change", "The Turning Year", "Live through a change of season", "clock", "task", "survival/root", False, None,
     "Each season lasts 24 days. The sidebar shows the season and day."),
    ("survival/first_winter", "Winter Is Here", "Crops stop growing outside in winter. Hope you stocked up", "snow_block", "task", "survival/season_change", False, None,
     "Winter nights are cold and bring more monsters. Animals won't breed until spring."),
    ("survival/greenhouse", "Greenhouse", "Harvest a fully grown crop in winter. Crops grow under a roof with light and heat", "wheat", "goal", "survival/first_winter", False, None,
     "A greenhouse grows at spring speed all year."),
    ("survival/full_year", "Full Circle", "Be online for all four seasons", "sunflower", "challenge", "survival/first_winter", False, SEASONS,
     "Spring grows crops faster and can give twin animals. Autumn harvests can give extra."),
    ("survival/broken", "Wear and Tear", "Use an item until it Breaks. It isn't gone, but it does nothing until repaired", "damaged_anvil", "task", "survival/root", False, None,
     "Repair Broken items in an anvil, or with mending."),
    ("survival/repaired", "Good as New", "Repair a Broken item", "anvil", "task", "survival/broken", False, None,
     "Anvil repairs cost materials, never levels."),
    ("survival/enchant", "Lapis, Not Levels", "Enchant an item. Enchanting costs Lapis now, never levels", "enchanting_table", "task", "survival/root", False,
     {"trigger": "minecraft:enchanted_item"}, "Your levels are your health. Lapis pays for enchanting."),
    # Frontier
    ("frontier/level_10", "Beyond the Walls", "Enter a zone with level 10 mobs. Zones get more dangerous the further you go from spawn", "iron_sword", "task", "frontier/root", False, None,
     "Rare biomes are a few levels harder than their neighbors."),
    ("frontier/level_40", "Frontier", "Enter a zone with level 40 mobs", "diamond_sword", "goal", "frontier/level_10", False, None,
     "Deep underground mobs get a few extra levels."),
    ("frontier/level_80", "Edge of the World", "Reach a level 80 zone in the Overworld", "netherite_sword", "challenge", "frontier/level_40", False, None,
     "Nothing out here is weaker than you."),
    ("frontier/nether", "Into the Fire", "Enter the Nether, where mobs start at level 40", "netherrack", "task", "frontier/level_10", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_nether"}}, "Nether zones climb to level 80 eight times faster."),
    ("frontier/end", "The Far End", "Enter the End, where mobs start at level 70", "end_stone", "goal", "frontier/nether", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_end"}}, "End mobs are among the strongest in the world."),
    ("frontier/player_10", "Growing Stronger", "Reach XP level 10. Every few levels gives you another heart", "experience_bottle", "task", "frontier/root", False, None,
     "You keep your level when you die."),
    ("frontier/player_40", "Seasoned Survivor", "Reach XP level 40", "golden_apple", "goal", "frontier/player_10", False, None,
     "Past level 30 each level takes a little more XP."),
    ("frontier/player_80", "Primordial", "Reach XP level 80 and 20 hearts", "enchanted_golden_apple", "challenge", "frontier/player_40", False, None,
     "The highest level there is."),
    ("frontier/explorer", "Explorer", "Discover 10 zones. The banner shows each zone's level range", "map", "task", "frontier/root", False, None,
     "A zone's name tells how dangerous it is."),
    ("frontier/cartographer", "Cartographer", "Discover 50 zones", "filled_map", "goal", "frontier/explorer", False, None,
     "Seasons change how zones look, never their level."),
    ("frontier/gray_mob", "Beneath You", "Kill a mob so far below your level that it gives no XP. Gray means move on", "rotten_flesh", "task", "frontier/root", True, None,
     "Gray mobs give no XP and no shards or modified items."),
    ("frontier/death", "Learn From It", "Die and respawn Wounded. You keep your level, but not your gear", "bone", "task", "frontier/root", False, None,
     "While Wounded you don't regenerate. The sidebar shows how long is left."),
    ("frontier/uncommon_mob", "Something's Different", "Kill an Uncommon mob. Its name shows its modifiers", "zombie_head", "task", "frontier/root", False, None,
     "The name's color is the mob's rarity. Rarer mobs drop better loot."),
    ("frontier/rare_mob", "Rare Breed", "Kill a Rare mob", "skeleton_skull", "task", "frontier/uncommon_mob", False, None,
     "Rare mobs are more common further from spawn."),
    ("frontier/epic_mob", "Elite Hunter", "Kill an Epic mob", "wither_skeleton_skull", "goal", "frontier/rare_mob", False, None,
     "Epic mobs carry five modifiers."),
    ("frontier/epic_80", "Apex Predator", "Kill a level 80 Epic mob", "dragon_head", "challenge", "frontier/epic_mob", False, None,
     "Few things are stronger."),
    ("frontier/freezing_mob", "Cold Shoulder", "Survive a hit from a Freezing mob. Its attacks chill you", "blue_ice", "task", "frontier/uncommon_mob", False, None,
     "Each Freezing hit lowers your body temperature. Insulation shortens the effect."),
    ("frontier/pet_level", "Loyal Friend", "Your tamed wolf earns its first level. Wolves level up by fighting with you", "bone", "task", "frontier/root", False, None,
     "Wolves earn XP from mobs they hit, even if you land the last blow."),
    ("frontier/pet_20", "Pack Leader", "Raise a wolf to level 20", "lead", "goal", "frontier/pet_level", False, None,
     "Each level gives your wolf more health and damage."),
    ("frontier/pet_80", "Old Faithful", "Raise a wolf to level 80", "name_tag", "challenge", "frontier/pet_20", False, None,
     "Name your wolf and its nameplate shows both, like Level 80 Rex."),
    ("frontier/fatigue", "Diminishing Returns", "Kill so many mobs in one place that drops and XP fall by half. Move on to find fresh hunting grounds", "iron_bars", "task", "frontier/root", True, None,
     "An area recovers over an hour."),
    # Treasure
    ("treasure/uncommon", "Not So Common", "Find an Uncommon item. More enchantments make an item rarer", "iron_sword", "task", "treasure/root", False, None,
     "Enchanted gear drops from mobs you kill and turns up in chests."),
    ("treasure/rare", "Rare Find", "Find a Rare item", "golden_sword", "task", "treasure/uncommon", False, None,
     "Higher-level zones drop better materials."),
    ("treasure/epic", "Epic Loot", "Find an Epic item", "diamond_sword", "goal", "treasure/rare", False, None,
     "Epic items carry seven enchantments or more."),
    ("treasure/epic_set", "Fully Kitted", "Wear four Epic armor pieces at once", "netherite_helmet", "challenge", "treasure/epic", False, None,
     "Shards of Resonance turn Rare items Epic."),
    ("treasure/high_item_level", "Frontier Forged", "Find an item of item level 60 or higher. Higher item levels roll higher ranks", "anvil", "goal", "treasure/rare", False, None,
     "An item's level comes from where it was found."),
    ("treasure/shard", "Shiny!", "Get a shard from a mob or a chest", "prismarine_shard", "task", "treasure/root", False, None,
     "Apply shards to gear in a smithing table, with no template."),
    ("treasure/tides", "Rising Tide", "Use a Shard of Tides to add an enchantment to an Uncommon item", "prismarine_shard", "task", "treasure/shard", False, None,
     "The new enchantment shows once the item is in your inventory."),
    ("treasure/upgrade", "Ascension", "Push an item up a rarity tier with a shard", "experience_bottle", "goal", "treasure/tides", False, None,
     "Uncommon has 1 to 3 enchantments, Rare 4 to 6, Epic 7 or more."),
    ("treasure/resonance", "Resonance", "Turn a Rare item Epic with a Shard of Resonance", "amethyst_shard", "goal", "treasure/upgrade", False, None,
     "Shards of Resonance only work on Rare items."),
    ("treasure/echoes", "Echoes of Perfection", "Reroll an enchantment on an Epic item with a Shard of Echoes", "echo_shard", "challenge", "treasure/resonance", False, None,
     "Echoes replaces one enchantment at random with a new one."),
    ("treasure/scrap", "Scrapper", "Break down enchanted gear in a grindstone", "grindstone", "task", "treasure/root", False, None,
     "Scrapping gives shard fragments matching the item's rarity."),
    ("treasure/fragments", "Nine Pieces", "Craft a shard from nine fragments", "crafting_table", "task", "treasure/scrap", False, None,
     "Fragments of the same shard combine in a crafting table."),
    ("treasure/lucky_scrap", "Lucky Break", "Get a whole shard from the grindstone", "prismarine_crystals", "task", "treasure/scrap", True, None,
     "Items with more enchantments and higher levels are likelier to give a whole shard."),
]


def advancement(parent, title, description, icon, frame, hidden, trigger, background=None, root=False):
    criterion = trigger if isinstance(trigger, dict) else {"trigger": "minecraft:impossible"}
    display = {
        "title": {"text": title},
        "description": {"text": description},
        "icon": {"id": f"minecraft:{icon}"},
        "frame": frame,
        "hidden": hidden,
    }
    if root:
        display |= {"background": background, "show_toast": False, "announce_to_chat": False}
    if trigger == SEASONS:
        data = {"criteria": {season: {"trigger": "minecraft:impossible"} for season in SEASONS},
                "display": display, "requirements": [[season] for season in SEASONS]}
    else:
        data = {"criteria": {"done": criterion}, "display": display, "requirements": [["done"]]}
    if parent:
        data = {"parent": f"primordial:{parent}"} | data
    return data


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    tips = {}
    for tab, (title, description, icon, background, trigger) in TABS.items():
        write(OUT / tab / "root.json", advancement(None, title, description, icon, "task", False, trigger, background, root=True))
    for id_, title, description, icon, frame, parent, hidden, trigger, tip in ROWS:
        write(OUT / f"{id_}.json", advancement(parent, title, description, icon, frame, hidden, trigger))
        tips[id_] = tip
    write(TIPS, tips)
    print(f"{len(TABS) + len(ROWS)} advancements")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


main()
