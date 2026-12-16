"""Export the Presets sheet of modifiers.xlsx to the mod's built-in config defaults.

Usage: python tools/export_defaults.py   (needs openpyxl: pip install openpyxl)

Writes src/main/resources/data/primordial/defaults/:
  standard/<file>.json   every value of the Standard preset
  casual/<file>.json     only the values that differ from Standard
  hardcore/<file>.json   only the values that differ from Standard
  descriptions.json      setting name, unit and notes per key, used for the JSON Schemas
  item_modifiers.json    every row of the Item modifiers sheet
  (the Shards and Temperature sheets' values go into loot.json and temperature.json in every preset)
  insulation.json        the Insulation sheet: points per armor piece by item id
  armor.json             the ARMOR REBALANCE sheet: armor, toughness and durability per armor piece
  mob_modifiers.json     every row of the Mob modifiers sheet; mob columns are entity ids (Cave Spider -> cave_spider)
"""
import json
import sys
from pathlib import Path

import openpyxl

ROOT = Path(__file__).resolve().parent.parent
SHEET = ROOT / "modifiers.xlsx"
OUT = ROOT / "src/main/resources/data/primordial/defaults"

# Presets sheet "System" column -> config file
FILES = {
    "Player": "player",
    "Mob levels": "levels",
    "Zones": "levels",
    "Rarity": "rarity",
    "Temperature": "temperature",
    "Seasons": "seasons",
    "Loot": "loot",
    "Enchanting": "enchanting",
    "HUD": "hud",
    "World": "world",
}
PRESETS = {"casual": 4, "standard": 5, "hardcore": 6}  # column index (0-based)


def convert(value, unit):
    if unit and str(unit).startswith("1 ="):
        return bool(value)
    if isinstance(value, float) and value.is_integer():
        return int(value)
    return round(value, 10) if isinstance(value, float) else value


def main():
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Presets"]
    rows = {}  # key -> (file, values per preset, description, sheet row)
    for number, row in enumerate(sheet.iter_rows(min_row=6, values_only=True), start=6):
        system, setting, unit, key, notes = row[0], row[1], row[2], row[7], row[8]
        if not key:
            continue
        if system not in FILES:
            sys.exit(f"Row {number}: unknown system '{system}'. Add it to FILES in {Path(__file__).name}.")
        values = {preset: convert(row[column], unit) for preset, column in PRESETS.items()}
        if any(v is None for v in values.values()):
            sys.exit(f"Row {number}: '{key}' is missing a preset value.")
        if key in rows:
            previous = rows[key]
            if previous[1] != values:
                sys.exit(f"Rows {previous[3]} and {number}: '{key}' appears twice with different values.")
            print(f"Warning: '{key}' appears on rows {previous[3]} and {number} with the same values; using row {number} ({system}).")
        description = {"name": setting, "unit": unit}
        if notes:
            description["notes"] = notes
        rows[key] = (FILES[system], values, description, number)
    for key, value, description in shard_rows():
        rows[key] = ("loot", {preset: value for preset in PRESETS}, description, "Shards")
    for key, value, description in temperature_rows():
        rows[key] = ("temperature", {preset: value for preset in PRESETS}, description, "Temperature")

    files = {preset: {} for preset in PRESETS}
    descriptions = {}
    for key, (file, values, description, _) in rows.items():
        descriptions.setdefault(file, {})[key] = description
        for preset, value in values.items():
            if preset == "standard" or value != values["standard"]:
                files[preset].setdefault(file, {})[key] = value

    for preset in PRESETS:
        directory = OUT / preset
        directory.mkdir(parents=True, exist_ok=True)
        for old in directory.glob("*.json"):
            old.unlink()
        for file, values in files[preset].items():
            write(directory / f"{file}.json", values)
    write(OUT / "descriptions.json", descriptions)
    print(f"Exported {len(rows)} values to {OUT.relative_to(ROOT)}")
    export_modifiers("Item modifiers", "item_modifiers", "items")
    export_modifiers("Mob modifiers", "mob_modifiers", "mobs")
    export_insulation()
    export_armor()


# Temperature sheet: environment factor label -> temperature.json key
TEMPERATURE_FACTORS = {
    "Snowy biome": "env_snowy", "Desert / badlands": "env_desert", "Nether": "env_nether", "The End": "env_end",
    "Winter": "env_winter", "Spring / autumn": "env_spring_autumn", "Summer": "env_summer",
    "Night (surface)": "env_night", "Night in desert": "env_night_desert", "Rain": "env_rain", "Snowfall": "env_snowfall",
    "Thunderstorm": "env_thunderstorm", "Per 8 blocks above Y 100": "env_altitude", "Underground pull toward 0": "env_underground_pull",
    "Heat source, max": "env_heat_source", "Standing in water": "env_water", "Insulation heat in hot places": "env_insulation_heat",
    "Water speeds temperature change": "water_speed",
    "Cold: slower movement": "cold_slowness", "Cold: slower mining": "cold_mining_slowness", "Hot: slower attacks": "hot_attack_slowness",
    "Hunger drain": "hunger_drain", "Freezing hit chill": "freezing_hit_chill", "Insulation shortens Freezing": "freezing_insulation",
    "Freezing slows warming": "freezing_slows_warming",
    "Swimming": "wet_swimming", "In rain": "wet_rain", "In powder snow": "wet_powder_snow",
    "Natural drying": "dry_natural", "Drying by a heat source, max": "dry_heat_source", "Drying per 10 degrees of warmth": "dry_warmth",
}
WETNESS_STATES = {"Damp": "damp", "Wet": "wet", "Soaked": "soaked", "Drenched": "drenched"}
STATE_EFFECT_UNITS = {"water_speed": "×", "freezing_insulation": "share", "freezing_slows_warming": "share","cold_slowness": "share", "cold_mining_slowness": "share", "hot_attack_slowness": "share", "hunger_drain": "exhaustion per second",
                      "wet_swimming": "wetness per second", "wet_in_water": "wetness per second", "wet_rain": "wetness per second",
                      "wet_powder_snow": "wetness per second", "dry_natural": "wetness per second", "dry_heat_source": "wetness per second",
                      "dry_warmth": "wetness per second"}
# Body states: name -> key of the bound where the state starts, counted away from Comfortable
TEMPERATURE_STATES = {"Freezing": "freezing_at", "Cold": "cold_at", "Chilly": "chilly_at", "Warm": "warm_at", "Hot": "hot_at",
                      "Heat stroke": "heat_stroke_at"}


def temperature_rows():
    """The Temperature sheet as temperature.json keys, same in every preset. "Standing in water" appears twice:
    first as a temperature factor, then as a wetness rate."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Temperature"]
    out = []
    in_wetness = False
    for row in sheet.iter_rows(values_only=True):
        label = row[0]
        if label == "Wetness per second":
            in_wetness = True
        if not isinstance(row[1], (int, float)):
            continue
        key = "wet_in_water" if in_wetness and label == "Standing in water" else TEMPERATURE_FACTORS.get(label)
        if key:
            note = {"notes": row[2]} if row[2] else {}
            out.append((key, convert(row[1], None), {"name": label, "unit": STATE_EFFECT_UNITS.get(key, "temperature"), **note}))
        elif label in TEMPERATURE_STATES:
            start = row[1] if label in ("Warm", "Hot", "Heat stroke") else row[2]
            out.append((TEMPERATURE_STATES[label], convert(start, None), {"name": f"{label} starts at", "unit": "body temperature"}))
        elif label in WETNESS_STATES:
            name = WETNESS_STATES[label]
            out.append((f"{name}_at", convert(row[1], None), {"name": f"{label} starts at", "unit": "wetness"}))
            out.append((f"{name}_insulation", convert(row[3], None), {"name": f"Insulation while {label}", "unit": "multiplier"}))
    expected = len(TEMPERATURE_FACTORS) + 1 + len(TEMPERATURE_STATES) + 2 * len(WETNESS_STATES)
    if len(out) != expected:
        sys.exit(f"Temperature sheet: expected {expected} values, found {len(out)}.")
    return out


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


def export_armor():
    """ARMOR REBALANCE sheet, the MODDED tables (columns I-L): armor, toughness and durability per piece."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["ARMOR REBALANCE"]
    rows = list(sheet.iter_rows(min_col=9, max_col=12, values_only=True))
    pieces = ["helmet", "chestplate", "leggings", "boots"]
    stats = {}
    for i, row in enumerate(rows):
        if isinstance(row[0], str) and row[0].endswith(" ARMOR MODDED"):
            material = row[0].removesuffix(" ARMOR MODDED").lower()
            body = [r for r in rows[i + 1:i + 6] if r[0] is not None][:4]
            for piece, (name, armor, toughness, durability) in zip(pieces, body):
                if name.lower() != piece:
                    sys.exit(f"ARMOR REBALANCE: expected {piece} under {row[0]}, found {name}")
                stats[f"minecraft:{material}_{piece}"] = {"armor": convert(armor, None), "toughness": convert(toughness, None),
                                                          "durability": int(durability)}
    if len(stats) != 28:
        sys.exit(f"ARMOR REBALANCE: expected 7 armor sets, found {len(stats) // 4}")
    write(OUT / "armor.json", stats)
    print(f"Exported armor for {len(stats)} items")


def shard_rows():
    """The Shards sheet, as loot.json keys named after each shard (tides, resonance, echoes); same in every preset."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)["Shards"]
    shards = {}  # rarity name -> shard id
    out = []
    for row in sheet.iter_rows(values_only=True):
        name = row[0]
        if isinstance(name, str) and name.startswith("Shard of ") and row[4] is not None:
            shard = name.removeprefix("Shard of ").lower()
            shards[row[2]] = shard
            low, high = (int(n) for n in str(row[6]).replace("–", "-").split("-"))
            out += [
                (f"{shard}_drop_level", int(row[4]), {"name": f"{name}: drops from mob level", "unit": "level"}),
                (f"{shard}_drop_chance", convert(row[5], None), {"name": f"{name}: base drop chance", "unit": "%",
                                                                 "notes": "Doubles from the band's first level to the next shard's"}),
                (f"{shard}_scrap_fragments_min", low, {"name": f"{name}: fewest fragments per scrap", "unit": "fragments"}),
                (f"{shard}_scrap_fragments_max", high, {"name": f"{name}: most fragments per scrap", "unit": "fragments"}),
                (f"{shard}_fragments_per_shard", int(row[7]), {"name": f"{name}: fragments per shard", "unit": "fragments"}),
            ]
        elif name in shards and isinstance(row[1], (int, float)):
            shard = shards[name]
            out += [
                (f"{shard}_whole_base", convert(row[1], None), {"name": f"{name} scrap: whole shard base chance", "unit": "%"}),
                (f"{shard}_whole_per_modifier", convert(row[2], None), {"name": f"{name} scrap: chance per modifier", "unit": "%"}),
                (f"{shard}_whole_per_level", convert(row[3], None), {"name": f"{name} scrap: chance per item level", "unit": "%"}),
            ]
    if len(out) != 24:
        sys.exit(f"Shards sheet: expected 3 shards with drop and scrap values, found {len(out)} values.")
    return out


def export_modifiers(sheet_name, file, field):
    """A modifier sheet: one row per modifier from row 4, item type or mob columns from M (12) on, header on row 3."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)[sheet_name]
    header = [cell.value for cell in sheet[3]]
    types = {column: str(name).lower().replace(" ", "_") for column, name in enumerate(header) if column >= 12 and name}
    modifiers = {}
    for number, row in enumerate(sheet.iter_rows(min_row=4, values_only=True), start=4):
        key, name, description, minimum, maximum, unit, weight, on = row[0], row[1], row[3], row[4], row[5], row[6], row[7], row[8]
        if not key or not name:
            continue
        if key in modifiers:
            sys.exit(f"{sheet_name} row {number}: '{key}' appears twice.")
        modifiers[key] = {
            "name": name,
            "description": description or "",
            "min": convert(float(minimum or 0), None),
            "max": convert(float(maximum or 0), None),
            "unit": unit or "",
            "weight": int(weight),
            "enabled": on == "Y",
            field: [types[column] for column in types if row[column]],
        }
    write(OUT / f"{file}.json", modifiers)
    print(f"Exported {len(modifiers)} rows of {sheet_name}")


def write(path, data):
    path.write_text(json.dumps(data, indent="\t", ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
