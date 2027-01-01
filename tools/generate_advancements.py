"""Writes the four Primordial advancement tabs (coredoc section 19), and the hidden advancements that put
Primordial's recipes in the recipe book.

Each row: id, title, description, icon item, frame, parent, hidden, trigger. A trigger of None is an
`impossible` criterion that the mod grants from code (obujekuto.primordial.advancement.Advancements).
Run after editing a table:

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
    "frontier": ("Primordial: Frontier", "The wild is dangerous until you make it home.", "compass", "minecraft:block/stone", TICK),
    "treasure": ("Primordial: Treasure", "Every item has a story.", "enchanted_book", "minecraft:block/amethyst_block", None),
    "brewing": ("Primordial: Brewing", "One ingredient is all it takes. Mostly.", "brewing_stand", "minecraft:block/nether_bricks", None),
}

ROWS = [
    # Survival
    ("survival/chilly", "A Chill in the Air", "Let your body temperature drop to 0 °C. Watch the scoreboard", "snowball", "task", "survival/root", False, None),
    ("survival/warm_up", "Warm Hands", "Warm up from 0 °C or colder next to a campfire, furnace or other heat source", "campfire", "task", "survival/chilly", False, None),
    ("survival/frozen", "Frostbite", "Get the Freezing effect, from cold or from a Frostbitten mob", "powder_snow_bucket", "task", "survival/chilly", False, None),
    ("survival/warm", "Breaking a Sweat", "Let your body temperature rise to 41 °C", "blaze_powder", "task", "survival/root", False, None),
    ("survival/heat_stroke", "Heat Stroke", "Overheat until heat stroke blinds you. Shade, water or lighter clothes help", "magma_block", "task", "survival/warm", False, None),
    ("survival/cave_shelter", "Cool Down Below", "Shelter underground, where temperature stays mild all year", "stone", "task", "survival/warm", False, None),
    ("survival/wet", "Caught in the Rain", "Get Wet. Wet clothes keep you warm only half as well", "water_bucket", "task", "survival/root", False, None),
    ("survival/drenched", "Soaked to the Bone", "Get Drenched. Soaked-through clothes keep no warmth in, and the wet chills you", "kelp", "task", "survival/wet", False, None),
    ("survival/dry_off", "Drip Dry", "Dry off from Soaked to Dry", "sponge", "task", "survival/drenched", False, None),
    ("survival/dressed_warm", "Bundled Up", "Wear 40 insulation. Leather insulates; most metal armor doesn't", "leather_chestplate", "goal", "survival/wet", False, None),
    ("survival/best_dressed", "Dressed for the End of the World", "Wear 70 insulation. Leather alone gives 40; Insulated adds the rest", "netherite_chestplate", "challenge", "survival/dressed_warm", False, None),
    ("survival/season_change", "The Turning Year", "Live through a change of season", "clock", "task", "survival/root", False, None),
    ("survival/first_winter", "Winter Is Here", "Crops stop growing outside in winter. Hope you stocked up", "snow_block", "task", "survival/season_change", False, None),
    ("survival/greenhouse", "Greenhouse", "Harvest a fully grown crop in winter. Crops grow under a roof with light and heat", "wheat", "goal", "survival/first_winter", False, None),
    ("survival/full_year", "Full Circle", "Be online for all four seasons", "sunflower", "challenge", "survival/first_winter", False, SEASONS),
    ("survival/broken", "Wear and Tear", "Use an item until it Breaks. It isn't gone, but it does nothing until repaired", "damaged_anvil", "task", "survival/root", False, None),
    ("survival/repaired", "Good as New", "Repair a Broken item", "anvil", "task", "survival/broken", False, None),
    # Frontier
    ("frontier/nether", "Into the Fire", "Enter the Nether. It never fully calms down", "netherrack", "task", "frontier/root", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_nether"}}),
    ("frontier/end", "The Far End", "Enter the End, the most dangerous place there is", "end_stone", "goal", "frontier/nether", False,
     {"trigger": "minecraft:changed_dimension", "conditions": {"to": "minecraft:the_end"}}),
    ("frontier/uncommon_mob", "Something's Different", "Kill an Uncommon mob. Its name shows its modifiers", "zombie_head", "task", "frontier/root", False, None),
    ("frontier/rare_mob", "Rare Breed", "Kill a Rare mob", "skeleton_skull", "task", "frontier/uncommon_mob", False, None),
    ("frontier/epic_mob", "Elite Hunter", "Kill an Epic mob", "wither_skeleton_skull", "goal", "frontier/rare_mob", False, None),
    ("frontier/legendary_mob", "Legend Slayer", "Kill a Legendary mob", "dragon_head", "challenge", "frontier/epic_mob", False, None),
    ("frontier/freezing_mob", "Cold Shoulder", "Survive a hit from a Frostbitten mob. Its attacks chill you", "blue_ice", "task", "frontier/uncommon_mob", False, None),
    ("frontier/wolf_armor", "Good Dog", "Put enchanted armor on your wolf", "wolf_armor", "task", "frontier/root", False, None),
    ("frontier/wolf_epic", "Alpha", "Put Epic armor on your wolf", "lead", "challenge", "frontier/wolf_armor", False, None),
    ("frontier/fatigue", "Diminishing Returns", "Kill so many mobs in one place that XP falls by half. Move on to find fresh hunting grounds", "iron_bars", "task", "frontier/root", True, None),
    # Treasure
    ("treasure/uncommon", "Not So Common", "Find an Uncommon item. Its name colour shows its rarity", "iron_sword", "task", "treasure/root", False, None),
    ("treasure/rare", "Rare Find", "Find a Rare item", "golden_sword", "task", "treasure/uncommon", False, None),
    ("treasure/epic", "Epic Loot", "Find an Epic item", "diamond_sword", "goal", "treasure/rare", False, None),
    ("treasure/legendary", "The Stuff of Legend", "Find a Legendary item", "netherite_sword", "challenge", "treasure/epic", False, None),
    ("treasure/epic_set", "Fully Kitted", "Wear four Epic armor pieces at once", "netherite_helmet", "challenge", "treasure/epic", False, None),
    ("treasure/book", "Spoils", "Get an enchanted book from a Rare or stronger mob", "enchanted_book", "task", "treasure/root", False, None),
    ("treasure/rank_x", "To the Max", "Get an enchantment to the highest rank", "experience_bottle", "goal", "treasure/book", False, None),
    ("treasure/full", "Overloaded", "Have as many enchantments on one item as it can hold", "enchanting_table", "challenge", "treasure/rank_x", False, None),
    ("treasure/disenchant", "Off the List", "Remove an enchantment with a grindstone. The top slot removes the top one, the bottom slot the bottom one", "grindstone", "task", "treasure/root", False, None),
    # Brewing
    ("brewing/first", "Simple Recipe", "Brew a potion. Most need only water bottles and one ingredient", "potion", "task", "brewing/root", False, None),
    ("brewing/longest", "The Long Haul", "Brew a potion that lasts as long as possible. Add sugar, then redstone, then glowstone dust", "clock", "goal", "brewing/first", False, None),
    ("brewing/rank_three", "Full Strength", "Brew a rank III potion. Add nether wart, then popped chorus fruit", "popped_chorus_fruit", "goal", "brewing/first", False, None),
    ("brewing/mix", "Two in One", "Mix two potions. Put one in the ingredient slot", "splash_potion", "task", "brewing/first", False, None),
    ("brewing/mix_three", "Triple Mix", "Mix three potions in one bottle. About half of these brews fail", "dragon_breath", "challenge", "brewing/mix", False, None),
    ("brewing/blast", "Handle with Care", "Be near a brewing stand when it blows up. Mixing potions and skipping steps is risky", "tnt", "task", "brewing/first", False, None),
    ("brewing/strange", "Mystery Drink", "Get a Strange Potion from a failed brew. Drink it to find out what it does", "suspicious_stew", "task", "brewing/blast", False, None),
]

COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
          "brown", "green", "red", "black"]
DIAMOND_NUGGET = {"items": "minecraft:firework_star", "predicates": {"minecraft:custom_data": {"primordial": {"marker": "diamond_nugget"}}}}


def dyed(material):
    return [f"minecraft:{color}_{material}" for color in COLORS]


# Recipe book: having any of the items (ids, a #tag or an item predicate) unlocks the recipes. The stonecutter needs none.
RECIPES = {
    "diamond_from_nuggets": (DIAMOND_NUGGET, ["diamond_from_nuggets"]),
    "diamond_nuggets_from_diamond": ("minecraft:diamond", ["diamond_nuggets_from_diamond"]),
    "chainmail": ("minecraft:iron_nugget", [f"chainmail_{piece}" for piece in ("helmet", "chestplate", "leggings", "boots")]),
    "string": ("#minecraft:wool", ["string_from_wool"]),
    "ice": ("minecraft:packed_ice", ["ice_from_packed_ice"]),
    "ice_balls_from_ice": ("minecraft:ice", ["ice_balls_from_ice"]),
    "packed_ice": ("minecraft:blue_ice", ["packed_ice_from_blue_ice"]),
    "quartz": ("minecraft:quartz_block", ["quartz_from_quartz_block"]),
    "leather": ("minecraft:rotten_flesh", ["leather_from_smelting_rotten_flesh"]),
    "iron_nugget": (["minecraft:shears", "minecraft:flint_and_steel", "minecraft:shield", "minecraft:crossbow"],
                    ["iron_nugget_from_smelting_tools", "iron_nugget_from_blasting_tools"]),
    "copper_nugget": ("minecraft:brush", ["copper_nugget_from_smelting_tools", "copper_nugget_from_blasting_tools"]),
    "concrete_powder": ("#minecraft:concrete_powders", [f"dye_{one}{color}_concrete_powder" for one in ("", "one_") for color in COLORS]),
    "stained_glass": (["minecraft:glass", *dyed("stained_glass")], [f"dye_one_{color}_stained_glass" for color in COLORS]),
    "stained_glass_pane": (["minecraft:glass_pane", *dyed("stained_glass_pane")], [f"dye_one_{color}_stained_glass_pane" for color in COLORS]),
    "terracotta": ("#minecraft:terracotta", [f"dye_one_{color}_terracotta" for color in COLORS]),
}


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
    for name, (items, recipes) in RECIPES.items():
        write(OUT / f"recipes/{name}.json", {
            "parent": "minecraft:recipes/root",
            "criteria": {"has_item": {"trigger": "minecraft:inventory_changed",
                                      "conditions": {"items": [items if isinstance(items, dict) else {"items": items}]}}},
            "rewards": {"recipes": [f"primordial:{recipe}" for recipe in recipes]},
        })
    print(f"{len(TABS) + len(ROWS)} advancements, {len(RECIPES)} recipe unlocks")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


main()
