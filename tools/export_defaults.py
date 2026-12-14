"""Export the Presets sheet of modifiers.xlsx to the mod's built-in config defaults.

Usage: python tools/export_defaults.py   (needs openpyxl: pip install openpyxl)

Writes src/main/resources/data/primordial/defaults/:
  standard/<file>.json   every value of the Standard preset
  casual/<file>.json     only the values that differ from Standard
  hardcore/<file>.json   only the values that differ from Standard
  descriptions.json      setting name, unit and notes per key, used for the JSON Schemas
  item_modifiers.json    every row of the Item modifiers sheet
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


def export_modifiers(sheet_name, file, field):
    """A modifier sheet: one row per modifier from row 4, item type or mob columns from M (12) on, header on row 3."""
    sheet = openpyxl.load_workbook(SHEET, data_only=True)[sheet_name]
    header = [cell.value for cell in sheet[3]]
    types = {column: str(name).lower().replace(" ", "_") for column, name in enumerate(header) if column >= 12 and name}
    modifiers = {}
    for number, row in enumerate(sheet.iter_rows(min_row=4, values_only=True), start=4):
        key, name, minimum, maximum, unit, weight, on = row[0], row[1], row[4], row[5], row[6], row[7], row[8]
        if not key or not name:
            continue
        if key in modifiers:
            sys.exit(f"{sheet_name} row {number}: '{key}' appears twice.")
        modifiers[key] = {
            "name": name,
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
