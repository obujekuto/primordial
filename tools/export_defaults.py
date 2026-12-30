"""Export the Settings sheet of modifiers.xlsx to the mod's built-in config defaults.

Usage: python tools/export_defaults.py   (needs openpyxl: pip install openpyxl)

Writes src/main/resources/data/primordial/defaults/:
  <file>.json            every value of one config file (player.json, danger.json, ...)
  descriptions.json      setting name, unit and notes per key, used for the JSON Schemas
  item_modifiers.json    the Item modifiers sheet's own enchantments: every row whose Type isn't Vanilla
  (the Temperature sheet's values go into temperature.json)
  insulation.json        the Insulation sheet: points per armor piece by item id
  biomes.json            the Biomes sheet: environment temperature per Overworld and Nether biome id
  chest_danger.json      the Chest loot sheet: danger per structure chest loot table, 0 to 1
  heat_sources.json      the Temperature sheet's Heat sources table: warmth and reach per block id
  patrols.json           the Patrols sheet's rules; patrol_members.json its "Who joins" table
  damage_targets.json    the Mob damage sheet: the hits mobs are evened out toward as they get rarer
  armor.json             the ARMOR REBALANCE sheet: armor and durability per armor piece
  enchantability.json    the ARMOR REBALANCE sheet, the Enchantability table: per item
  vanilla_enchants.json  the Item modifiers sheet's versions of vanilla enchantments: its rows of Type Vanilla
  mob_modifiers.json     every row of the Mob modifiers sheet; mob columns are entity ids (Cave Spider -> cave_spider),
                         except killer_bunny (a rabbit of the evil variant)
  quest_pool.json        the Quests sheet: the tasks each villager profession gives; targets are a list of choices,
                         each a list of ids
  food.json              the Food sheet: nutrition and saturation per food
  potions.json           the Potions sheet: ingredient, length, strengths and cooldown per potion
"""
import json
import sys
from pathlib import Path

import openpyxl

ROOT = Path(__file__).resolve().parent.parent
SHEET = ROOT / "modifiers.xlsx"
OUT = ROOT / "src/main/resources/data/primordial/defaults"

# Settings sheet "System" column -> config file
FILES = {
    "Player": "player",
    "Danger": "danger",
    "Combat": "combat",
    "Rarity": "rarity",
    "Temperature": "temperature",
    "Seasons": "seasons",
    "Loot": "loot",
    "Enchanting": "enchanting",
    "HUD": "hud",
    "World": "world",
    "Quests": "quests",
    "Brewing": "brewing",
}


def convert(value, unit):
    if unit and str(unit).startswith("1 ="):
        return bool(value)
    if isinstance(value, float) and value.is_integer():
        return int(value)
    return round(value, 10) if isinstance(value, float) else value


def main():
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Settings"]
    rows = {}  # key -> (file, value, description, sheet row)
    for number, row in enumerate(sheet.iter_rows(min_row=6, values_only=True), start=6):
        system, setting, unit, value, key, notes = row[0], row[1], row[2], row[3], row[4], row[5]
        if not key:
            continue
        if system not in FILES:
            sys.exit(f"Row {number}: unknown system '{system}'. Add it to FILES in {Path(__file__).name}.")
        value = convert(value, unit)
        if value is None:
            sys.exit(f"Row {number}: '{key}' is missing a value.")
        if key in rows:
            previous = rows[key]
            if previous[1] != value:
                sys.exit(f"Rows {previous[3]} and {number}: '{key}' appears twice with different values.")
            print(f"Warning: '{key}' appears on rows {previous[3]} and {number} with the same value; using row {number} ({system}).")
        description = {"name": setting, "unit": unit}
        if notes:
            description["notes"] = notes
        rows[key] = (FILES[system], value, description, number)
    for key, value, description in temperature_rows():
        rows[key] = ("temperature", value, description, "Temperature")
    for key, value, description in patrol_rows():
        rows[key] = ("patrols", value, description, "Patrols")

    files = {}
    descriptions = {}
    for key, (file, value, description, _) in rows.items():
        descriptions.setdefault(file, {})[key] = description
        files.setdefault(file, {})[key] = value

    for old in ("casual", "standard", "hardcore"):
        directory = OUT / old
        if directory.exists():
            for path in directory.glob("*.json"):
                path.unlink()
            directory.rmdir()
    for file, values in files.items():
        write(OUT / f"{file}.json", values)
    write(OUT / "descriptions.json", descriptions)
    print(f"Exported {len(rows)} values to {OUT.relative_to(ROOT)}")
    write_modifiers("item_modifiers", read_modifiers("Item modifiers", "items", lambda type_: type_ != "Vanilla"))
    write_modifiers("vanilla_enchants", read_modifiers("Item modifiers", "items", lambda type_: type_ == "Vanilla"))
    write_modifiers("mob_modifiers", read_modifiers("Mob modifiers", "mobs"))
    export_insulation()
    export_biomes()
    export_chest_danger()
    export_heat_sources()
    export_patrol_members()
    export_damage_targets()
    export_armor()
    export_enchantability()
    export_quest_pool()
    export_food()
    export_potions()


# Temperature sheet: environment factor label -> temperature.json key
TEMPERATURE_FACTORS = {
    "Snowy biome (°C)": "env_snowy", "Comfortable (°C)": "comfortable", "Desert / badlands (°C)": "env_desert", "Nether (°C)": "env_nether", "The End (°C)": "env_end",
    "Winter (°C)": "env_winter", "Spring / autumn (°C)": "env_spring_autumn", "Summer (°C)": "env_summer",
    "Night (surface) (°C)": "env_night", "Night in desert (°C)": "env_night_desert", "Rain": "env_rain", "Snowfall": "env_snowfall",
    "Thunderstorm": "env_thunderstorm", "Per 8 blocks above Y 100": "env_altitude", "Underground pull toward Comfortable": "env_underground_pull",
    "Shelter pull toward Comfortable": "env_shelter_pull", "Heat sources warm up to (°C)": "heat_source_max_c", "Standing in water": "env_water", "Heat trapped per insulation point": "env_insulation_heat",
    "Water speeds temperature change": "water_speed",
    "Cold: slower movement": "cold_slowness", "Cold: slower mining": "cold_mining_slowness", "Hot: slower movement": "hot_slowness", "Hot: slower mining": "hot_mining_slowness",
    "Hot: Darkness pulse": "hot_darkness_seconds", "Hot: Darkness every": "hot_darkness_interval",
    "Hunger drain": "hunger_drain", "Freezing hit chill": "freezing_hit_chill", "Insulation shortens Freezing": "freezing_insulation",
    "Freezing slows warming": "freezing_slows_warming",
    "Swimming": "wet_swimming", "In rain": "wet_rain", "In powder snow": "wet_powder_snow",
    "Natural drying": "dry_natural", "Drying by a heat source, max": "dry_heat_source", "Drying per 10 degrees of warmth": "dry_warmth",
}
WETNESS_STATES = {"Damp": "damp", "Wet": "wet", "Soaked": "soaked", "Drenched": "drenched"}
STATE_EFFECT_UNITS = {"water_speed": "×", "env_insulation_heat": "°C per point", "env_underground_pull": "share", "env_shelter_pull": "share", "freezing_insulation": "share", "freezing_slows_warming": "share","cold_slowness": "share", "cold_mining_slowness": "share", "hot_slowness": "share", "hot_mining_slowness": "share", "hot_darkness_seconds": "seconds", "hot_darkness_interval": "seconds", "hunger_drain": "share of hunger use",
                      "wet_swimming": "wetness per second", "wet_in_water": "wetness per second", "wet_rain": "wetness per second",
                      "wet_powder_snow": "wetness per second", "dry_natural": "wetness per second", "dry_heat_source": "wetness per second",
                      "dry_warmth": "wetness per second"}
# Body states: name -> key of the bound where the state starts, counted away from Comfortable. Freezing starts where
# freeze damage does, Overheating where heat stroke does.
TEMPERATURE_STATES = {"Freezing": "freezing_damage_at", "Frigid": "freezing_at", "Cold": "cold_at", "Warm": "warm_at", "Hot": "hot_at",
                      "Overheating": "heat_stroke_at"}
COLD_STATES = ("Freezing", "Frigid", "Cold")


def temperature_rows():
    """The Temperature sheet as temperature.json keys. "Standing in water" appears twice:
    first as a temperature factor, then as a wetness rate."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Temperature"]
    out = []
    in_wetness = False
    for row in sheet.iter_rows(values_only=True):
        label = row[0].removesuffix(" (°C)") if isinstance(row[0], str) else row[0]
        if label == "Wetness per second":
            in_wetness = True
        if not isinstance(row[1], (int, float)):
            continue
        # "Comfortable" is both a factor (its temperature) and a body state
        key = "wet_in_water" if in_wetness and label == "Standing in water" else TEMPERATURE_FACTORS.get(row[0])
        if key:
            note = {"notes": row[2]} if row[2] else {}
            out.append((key, convert(row[1], None), {"name": label, "unit": STATE_EFFECT_UNITS.get(key, "°C"), **note}))
        elif label in TEMPERATURE_STATES:
            start = row[2] if label in COLD_STATES else row[1]
            out.append((TEMPERATURE_STATES[label], convert(start, None), {"name": f"{label} starts at", "unit": "°C"}))
        elif label in WETNESS_STATES:
            name = WETNESS_STATES[label]
            out.append((f"{name}_at", convert(row[1], None), {"name": f"{label} starts at", "unit": "wetness"}))
            out.append((f"{name}_insulation", convert(row[3], None), {"name": f"Insulation while {label}", "unit": "multiplier"}))
            out.append((f"{name}_chill", convert(row[4], None), {"name": f"Temperature change while {label}", "unit": "°C"}))
    expected = len(TEMPERATURE_FACTORS) + 1 + len(TEMPERATURE_STATES) + 3 * len(WETNESS_STATES)
    if len(out) != expected:
        sys.exit(f"Temperature sheet: expected {expected} values, found {len(out)}.")
    return out


def export_heat_sources():
    """Temperature sheet, Heat sources table (columns F-H under a "Block" header): warmth and reach per block id."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Temperature"]
    rows = list(sheet.iter_rows(min_col=6, max_col=8, values_only=True))
    header = next(i for i, row in enumerate(rows) if row[0] == "Block")
    sources = {}
    for block, warmth, reach in rows[header + 1:]:
        if not block:
            break
        sources[minecraft(block)] = {"warmth": convert(warmth, None), "reach": convert(reach, None)}
    write(OUT / "heat_sources.json", sources)
    print(f"Exported {len(sources)} heat sources")


# Patrols sheet rules: config key -> unit (the sheet's "vanilla" size and the Pillager captain aren't settings)
PATROL_UNITS = {"max_spellcasters": "mobs", "max_ravagers": "mobs", "max_heavy": "mobs", "evoker_totem_chance": "share",
                "ravager_rider": "1 = yes", "roll_rarity": "1 = yes"}


def patrol_rows():
    """Patrols sheet, Rules table: setting, value, unit, config key, notes."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Patrols"]
    out = []
    for setting, value, unit, key, notes, *_ in sheet.iter_rows(min_row=6, values_only=True):
        if key in PATROL_UNITS:
            note = {"notes": notes} if notes else {}
            out.append((key, convert(value, PATROL_UNITS[key]), {"name": setting, "unit": PATROL_UNITS[key], **note}))
    if len(out) != len(PATROL_UNITS):
        sys.exit(f"Patrols sheet: expected {len(PATROL_UNITS)} rules, found {len(out)}.")
    return out


def export_patrol_members():
    """Patrols sheet, "Who joins" table: weight, max per patrol (blank = no cap), lowest danger and patrol size per mob."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Patrols"]
    rows = list(sheet.iter_rows(max_col=5, values_only=True))
    header = next(i for i, row in enumerate(rows) if row[0] == "Mob" and row[1] == "Weight")
    members = {}
    for mob, weight, most, danger, size in rows[header + 1:]:
        if not mob:
            break
        members[minecraft(mob)] = {"weight": int(weight), "max": int(most or 0), "from_danger": convert(float(danger or 0), None),
                                   "from_size": int(size or 1)}
    write(OUT / "patrol_members.json", members)
    print(f"Exported {len(members)} patrol members")


def export_damage_targets():
    """Mob damage sheet: the melee hit and shot (columns F and G) each mob is evened out toward, and its shot now (D)."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Mob damage"]
    rows = list(sheet.iter_rows(max_col=7, values_only=True))
    header = next(i for i, row in enumerate(rows) if row[0] == "Mob")
    targets = {}
    for mob, _, _, ranged_hit, _, melee_target, ranged_target in rows[header + 1:]:
        if not mob:
            break
        entity = "rabbit" if mob == "The Killer Bunny" else mob.lower().replace(" ", "_")
        targets[minecraft(entity)] = {"melee_target": convert(melee_target or 0, None), "ranged_target": convert(ranged_target or 0, None),
                                      "ranged_hit": convert(ranged_hit or 0, None)}
    write(OUT / "damage_targets.json", targets)
    print(f"Exported damage targets for {len(targets)} mobs")


def export_insulation():
    """Insulation sheet: points per armor piece, keyed by item id."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Insulation"]
    materials = {"Leather": "leather", "Copper": "copper", "Chainmail": "chainmail", "Iron": "iron", "Gold": "golden",
                 "Diamond": "diamond", "Netherite": "netherite"}
    pieces = ["helmet", "chestplate", "leggings", "boots"]
    points = {}
    for row in sheet.iter_rows(values_only=True):
        if row[0] in materials:
            for piece, value in zip(pieces, row[1:5]):
                points[f"minecraft:{materials[row[0]]}_{piece}"] = int(value or 0)
        elif row[0] == "Turtle Shell":
            points["minecraft:turtle_helmet"] = int(row[1])
        elif row[0] == "Elytra":
            points["minecraft:elytra"] = int(row[2])
    write(OUT / "insulation.json", points)
    print(f"Exported insulation for {len(points)} items")


def export_biomes():
    """Biomes sheet: environment temperature per Overworld biome, by name ("Snowy Plains" is minecraft:snowy_plains)."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Biomes"]
    rows = list(sheet.iter_rows(values_only=True))
    header = next(i for i, row in enumerate(rows) if row[0] == "Biome")
    column = next(i for i, title in enumerate(rows[header]) if str(title).startswith("Suggested °C"))
    temperatures = {"minecraft:" + row[0].lower().replace(" ", "_"): convert(row[column], None) for row in rows[header + 1:]
                    if isinstance(row[0], str) and isinstance(row[column], (int, float))}
    write(OUT / "biomes.json", temperatures)
    print(f"Exported temperatures for {len(temperatures)} biomes")


def export_chest_danger():
    """Chest loot sheet: danger per chest loot table id, or the start of several ("chests/bastion")."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Chest loot"]
    rows = list(sheet.iter_rows(max_col=2, values_only=True))
    header = next(i for i, row in enumerate(rows) if row[0] == "Loot table")
    danger = {minecraft(table): convert(float(value), None) for table, value in rows[header + 1:] if table}
    write(OUT / "chest_danger.json", danger)
    print(f"Exported danger for {len(danger)} chest loot tables")


def export_armor():
    """ARMOR REBALANCE sheet, the table of pieces (columns A-D): armor and durability per piece."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["ARMOR REBALANCE"]
    stats = {}
    for material, piece, armor, durability in sheet.iter_rows(min_row=5, max_col=4, values_only=True):
        if not material:
            break
        stats[f"minecraft:{material.lower()}_{piece.lower()}"] = {"armor": convert(armor, None), "durability": int(durability)}
    write(OUT / "armor.json", stats)
    print(f"Exported armor for {len(stats)} items")


def export_enchantability():
    """ARMOR REBALANCE sheet, the Enchantability table (columns I-J): one value per kind of gear, written out per item."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["ARMOR REBALANCE"]
    values = {}
    for name, value in sheet.iter_rows(min_row=5, min_col=9, max_col=10, values_only=True):
        if not name:
            break
        if name.endswith(" Weapons and Tools"):
            items = [f"{name.split()[0].lower()}_{tool}" for tool in ("sword", "spear", "axe", "pickaxe", "shovel", "hoe")]
        elif name.endswith(" Armor"):
            items = [f"{name.split()[0].lower()}_{piece}" for piece in ("helmet", "chestplate", "leggings", "boots")]
        else:
            items = ["turtle_helmet" if name == "Turtle Shell" else name.lower().replace(" ", "_")]
        values.update({f"minecraft:{item}": int(value) for item in items})
    write(OUT / "enchantability.json", values)
    print(f"Exported enchantability for {len(values)} items")


def read_modifiers(sheet_name, field, of_type=lambda type_: True):
    """A modifier sheet: one row per modifier from row 4, header on row 3, with Rank I and Rank X or one Value. Item type or mob columns start after
    Notes, or after a "From danger" column: the lowest danger (0 to 1) the modifier rolls at. Only rows whose Type passes of_type. IDs may have
    the primordial: namespace, which the config files leave out."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)[sheet_name]
    header = [cell.value for cell in sheet[3]]
    from_danger = header.index("From danger") if "From danger" in header else None
    first = (header.index("Notes") if from_danger is None else from_danger) + 1
    columns = {name: header.index(name) for name in ("ID", "Name", "What it does", "Unit", "Weight", "On?")}
    numbers = {"value": header.index("Value")} if "Value" in header else {"min": header.index("Rank I"), "max": header.index("Rank X")}
    types = {column: str(name).lower().replace(" ", "_") for column, name in enumerate(header) if column >= first and name}
    modifiers = {}
    for number, row in enumerate(sheet.iter_rows(min_row=4, values_only=True), start=4):
        key, name, description, unit, weight, on = (row[column] for column in columns.values())
        if key:
            key = key.removeprefix("primordial:")
        if not key or not name or not of_type(row[header.index("Type")]):
            continue
        if weight is None:
            print(f"{sheet_name} row {number}: '{key}' has no weight yet, skipped")
            continue
        if key in modifiers:
            sys.exit(f"{sheet_name} row {number}: '{key}' appears twice.")
        modifiers[key] = {
            "name": name,
            "description": description or "",
            **{field_name: convert(float(row[column] or 0), None) for field_name, column in numbers.items()},
            "unit": unit or "",
            "enabled": on == "Y",
            field: [types[column] for column in types if row[column]],
            "weight": int(weight),
        }
        if from_danger is not None:
            modifiers[key]["from_danger"] = convert(float(row[from_danger] or 0), None)
    return modifiers


def write_modifiers(file, modifiers):
    write(OUT / f"{file}.json", modifiers)
    print(f"Exported {len(modifiers)} rows to {file}.json")


def minecraft(name):
    """Sheet ids without a namespace are vanilla ones."""
    return name if ":" in name else f"minecraft:{name}"


def quest_target(kind, name):
    """One quest target id: sheep colors, fishing categories, "*", #tags and Y levels stay as written; other ids are vanilla."""
    if kind == "shear" or kind == "reach_y" or name == "*" or name.startswith("#") or (kind == "fish" and name in ("junk", "treasure")):
        return name
    return minecraft(name)


def export_quest_pool():
    """Quests sheet: one task per row from row 4. Targets: | separates choices, + joins ids into one choice.
    Picks (column K): how many choices one book asks for; 0 = any target counts. Book text (column N): the villager's words in the book.
    Count: one number, or one per choice (8|6) to make every picked choice its own objective.
    Chance (column F): against the other tasks of its profession and difficulty; column H shows the real one."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Quests"]
    tasks = {}
    for number, row in enumerate(sheet.iter_rows(min_row=4, values_only=True), start=4):
        key, profession, kind, targets, with_, chance, count, _, reward, text, picks = row[:11]
        story = row[13]
        if not key:
            continue
        if key in tasks:
            sys.exit(f"Quests row {number}: '{key}' appears twice.")
        choices = [[quest_target(kind, t.strip()) for t in choice.split("+") if t.strip()] for choice in str(targets).split("|") if choice.strip()]
        tasks[key] = {
            "profession": profession,
            "type": kind,
            "targets": choices,
            "picks": int(picks or 0),
            "with": (minecraft(str(with_)) if kind == "splash" else str(convert(with_, None))) if with_ is not None else "",
            "chance": convert(float(chance or 0), None),
            "count": [int(c) for c in count.split("|")] if isinstance(count, str) else int(count),
            "reward": convert(float(reward), None),
            "text": text,
            "story": story,
        }
    write(OUT / "quest_pool.json", tasks)
    print(f"Exported {len(tasks)} quests")


# Food sheet names that aren't the item's id with capitals; the None rows only add up other rows
FOOD_IDS = {
    "Cake_(all_slices_together)": None, "Cake_(single_slice)": "cake", "Raw_Beef": "beef", "Raw_Chicken": "chicken", "Raw_Cod": "cod",
    "Raw_Mutton": "mutton", "Raw_Porkchop": "porkchop", "Raw_Rabbit": "rabbit", "Raw_Salmon": "salmon", "Steak": "cooked_beef",
    "Suspicious_Stew_(Saturation_effect)": None,
}


def export_food():
    """Food sheet: below the "Food" header, the food's name, stack size and vanilla values (for reference), then hunger and saturation."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Food"]
    food = {}
    header = next(cell.row for cell in sheet["A"] if cell.value == "Food")
    for row in sheet.iter_rows(min_row=header + 1, values_only=True):
        name = row[0] and FOOD_IDS.get(row[0], row[0].lower())
        if not name:
            continue
        food[minecraft(name)] = {"nutrition": int(row[4]), "saturation": convert(float(row[5]), None)}
    write(OUT / "food.json", food)
    print(f"Exported {len(food)} foods")


def export_potions():
    """Potions sheet: from row 4. Brewed from: water, or potions joined by +. Blank ranks: the game or the rank itself sets the strength."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Potions"]
    potions = {}
    for row in sheet.iter_rows(min_row=4, max_col=8, values_only=True):
        if not row[0]:
            continue
        potions[row[0]] = {"ingredient": minecraft(row[1]), "from": row[2].split("+"), "length": row[3],
                           "strengths": [convert(float(value), None) for value in row[4:7] if value is not None],
                           "cooldown_seconds": convert(float(row[7] or 0), None)}
    write(OUT / "potions.json", potions)
    print(f"Exported {len(potions)} potions")


def write(path, data):
    path.write_text(json.dumps(data, indent="\t", ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
