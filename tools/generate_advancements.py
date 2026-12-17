"""Writes the three Primordial advancement tabs (coredoc section 19).

Each row: id, title, description, icon item, frame, parent, hidden, trigger. A trigger of None is an
`impossible` criterion that the mod grants from code (obujekuto.primordial.advancement.Advancements).
Run after editing the table:

    python tools/generate_advancements.py
"""
import json
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
OUT = ROOT / "data/primordial/advancement"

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
    ("survival/chilly", "A Chill in the Air", "Feel your body temperature drop to Chilly. Watch the scoreboard", "snowball", "task", "survival/root", False, None),
    ("survival/warm_up", "Warm Hands", "Warm up from Cold next to a campfire, furnace or other heat source", "campfire", "task", "survival/chilly", False, None),
    ("survival/frozen", "Frostbite", "Get the Freezing effect, from cold or from a Frostbitten mob", "powder_snow_bucket", "task", "survival/chilly", False, None),
    ("survival/warm", "Breaking a Sweat", "Feel your body temperature rise to Hot", "blaze_powder", "task", "survival/root", False, None),
    ("survival/heat_stroke", "Heat Stroke", "Overheat until heat stroke blinds you. Shade, water or lighter clothes help", "magma_block", "task", "survival/warm", False, None),
    ("survival/cave_shelter", "Cool Down Below", "Shelter underground, where temperature stays mild all year", "stone", "task", "survival/warm", False, None),
    ("survival/wet", "Caught in the Rain", "Get Wet. Wet clothes keep you warm only half as well", "water_bucket", "task", "survival/root", False, None),
    ("survival/drenched", "Soaked to the Bone", "Get Drenched. Now your clothes make you colder", "kelp", "task", "survival/wet", False, None),
    ("survival/dry_off", "Drip Dry", "Dry off from Soaked to Dry", "sponge", "task", "survival/drenched", False, None),
    ("survival/dressed_warm", "Bundled Up", "Reach High insulation (60%). Leather insulates; most metal armor doesn't", "leather_chestplate", "goal", "survival/wet", False, None),
    ("survival/best_dressed", "Dressed for the End of the World", "Reach Best insulation (80%)", "netherite_chestplate", "challenge", "survival/dressed_warm", False, None),
    ("survival/season_change", "The Turning Year", "Live through a change of season", "clock", "task", "survival/root", False, None),
    ("survival/first_winter", "Winter Is Here", "Crops stop growing outside in winter. Hope you stocked up", "snow_block", "task", "survival/season_change", False, None),
    ("survival/greenhouse", "Greenhouse", "Harvest a fully grown crop in winter. Crops grow under a roof with light and heat", "wheat", "goal", "survival/first_winter", False, None),
    ("survival/full_year", "Full Circle", "Be online for all four seasons", "sunflower", "challenge", "survival/first_winter", False, SEASONS),
    ("survival/broken", "Wear and Tear", "Use an item until it Breaks. It isn't gone, but it does nothing until repaired", "damaged_anvil", "task", "survival/root", False, None),
    ("survival/repaired", "Good as New", "Repair a Broken item", "anvil", "task", "survival/broken", False, None),
    ("survival/enchant", "Lapis, Not Levels", "Enchant an item. Enchanting costs Lapis now, never levels", "enchanting_table", "task", "survival/root", False,
     {"trigger": "minecraft:enchanted_item"}),
    # Frontier
    ("frontier/level_10", "Beyond the Walls", "Enter a zone with level 10 mobs. Zones get more dangerous the further you go from spawn", "iron_sword", "task", "frontier/root", False, None),
    ("frontier/level_40", "Frontier", "Enter a zone with level 40 mobs", "diamond_sword", "goal", "frontier/level_10", False, None),
    ("frontier/level_80", "Edge of the World", "Reach a level 80 zone in the Overworld", "netherite_sword", "challenge", "frontier/level_40", False, None),
    ("frontier/nether", "Into the Fire", "Enter the Nether, where mobs start at level 40", "netherrack", "task", "frontier/level_10", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_nether"}}),
    ("frontier/end", "The Far End", "Enter the End, where mobs start at level 70", "end_stone", "goal", "frontier/nether", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_end"}}),
    ("frontier/player_10", "Growing Stronger", "Reach XP level 10. Every few levels gives you another heart", "experience_bottle", "task", "frontier/root", False, None),
    ("frontier/player_40", "Seasoned Survivor", "Reach XP level 40", "golden_apple", "goal", "frontier/player_10", False, None),
    ("frontier/player_80", "Primordial", "Reach XP level 80 and 20 hearts", "enchanted_golden_apple", "challenge", "frontier/player_40", False, None),
    ("frontier/explorer", "Explorer", "Discover 10 zones. The banner shows each zone's level range", "map", "task", "frontier/root", False, None),
    ("frontier/cartographer", "Cartographer", "Discover 50 zones", "filled_map", "goal", "frontier/explorer", False, None),
    ("frontier/gray_mob", "Beneath You", "Kill a mob so far below your level that it gives no XP. Gray means move on", "rotten_flesh", "task", "frontier/root", True, None),
    ("frontier/death", "Learn From It", "Die and respawn. You keep your level, but not your gear", "bone", "task", "frontier/root", False, None),
    ("frontier/uncommon_mob", "Something's Different", "Kill an Uncommon mob. Its name shows its modifiers", "zombie_head", "task", "frontier/root", False, None),
    ("frontier/rare_mob", "Rare Breed", "Kill a Rare mob", "skeleton_skull", "task", "frontier/uncommon_mob", False, None),
    ("frontier/epic_mob", "Elite Hunter", "Kill an Epic mob", "wither_skeleton_skull", "goal", "frontier/rare_mob", False, None),
    ("frontier/epic_80", "Apex Predator", "Kill a level 80 Epic mob", "dragon_head", "challenge", "frontier/epic_mob", False, None),
    ("frontier/freezing_mob", "Cold Shoulder", "Survive a hit from a Frostbitten mob. Its attacks chill you", "blue_ice", "task", "frontier/uncommon_mob", False, None),
    ("frontier/pet_level", "Loyal Friend", "Your tamed wolf earns its first level. Wolves level up by fighting with you", "bone", "task", "frontier/root", False, None),
    ("frontier/pet_20", "Pack Leader", "Raise a wolf to level 20", "lead", "goal", "frontier/pet_level", False, None),
    ("frontier/pet_80", "Old Faithful", "Raise a wolf to level 80", "name_tag", "challenge", "frontier/pet_20", False, None),
    ("frontier/fatigue", "Diminishing Returns", "Kill so many mobs in one place that drops and XP fall by half. Move on to find fresh hunting grounds", "iron_bars", "task", "frontier/root", True, None),
    # Treasure
    ("treasure/uncommon", "Not So Common", "Find an Uncommon item. More enchantments make an item rarer", "iron_sword", "task", "treasure/root", False, None),
    ("treasure/rare", "Rare Find", "Find a Rare item", "golden_sword", "task", "treasure/uncommon", False, None),
    ("treasure/epic", "Epic Loot", "Find an Epic item", "diamond_sword", "goal", "treasure/rare", False, None),
    ("treasure/epic_set", "Fully Kitted", "Wear four Epic armor pieces at once", "netherite_helmet", "challenge", "treasure/epic", False, None),
    ("treasure/high_item_level", "Frontier Forged", "Find an item of item level 60 or higher. Higher item levels roll higher ranks", "anvil", "goal", "treasure/rare", False, None),
    ("treasure/shard", "Shiny!", "Get a shard from a mob or a chest", "prismarine_shard", "task", "treasure/root", False, None),
    ("treasure/tides", "Rising Tide", "Use a Shard of Tides to add an enchantment to an Uncommon item", "prismarine_shard", "task", "treasure/shard", False, None),
    ("treasure/upgrade", "Ascension", "Push an item up a rarity tier with a shard", "experience_bottle", "goal", "treasure/tides", False, None),
    ("treasure/resonance", "Resonance", "Turn a Rare item Epic with a Shard of Resonance", "amethyst_shard", "goal", "treasure/upgrade", False, None),
    ("treasure/echoes", "Echoes of Perfection", "Reroll an enchantment on an Epic item with a Shard of Echoes", "echo_shard", "challenge", "treasure/resonance", False, None),
    ("treasure/scrap", "Scrapper", "Break down enchanted gear in a grindstone", "grindstone", "task", "treasure/root", False, None),
    ("treasure/fragments", "Nine Pieces", "Craft a shard from nine fragments", "crafting_table", "task", "treasure/scrap", False, None),
    ("treasure/lucky_scrap", "Lucky Break", "Get a whole shard from the grindstone", "prismarine_crystals", "task", "treasure/scrap", True, None),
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
    for tab, (title, description, icon, background, trigger) in TABS.items():
        write(OUT / tab / "root.json", advancement(None, title, description, icon, "task", False, trigger, background, root=True))
    for id_, title, description, icon, frame, parent, hidden, trigger in ROWS:
        write(OUT / f"{id_}.json", advancement(parent, title, description, icon, frame, hidden, trigger))
    print(f"{len(TABS) + len(ROWS)} advancements")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


main()
