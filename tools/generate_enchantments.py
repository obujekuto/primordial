"""Writes a datapack enchantment for every item modifier, so modifiers show and work as vanilla enchantments.

Reads the exported defaults (src/main/resources/data/primordial/defaults/item_modifiers.json, from
tools/export_defaults.py). Each modifier becomes data/primordial/enchantment/<id>.json with:
  - max_level = its ranks, weight = its weight
  - supported_items = an item tag of the item types it rolls on
  - no effects: the mod applies every modifier in code, from the rank and the config's min and max
and joins #minecraft:non_treasure, so enchanting tables, villagers and loot offer it like a vanilla enchantment.

    python tools/generate_enchantments.py
"""
import json
import pathlib
import shutil

RESOURCES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
MODIFIERS = RESOURCES / "data/primordial/defaults/item_modifiers.json"
ENCHANTMENTS = RESOURCES / "data/primordial/enchantment"
ITEM_TAGS = RESOURCES / "data/primordial/tags/item/enchantable"
NON_TREASURE = RESOURCES / "data/minecraft/tags/enchantment/non_treasure.json"

ARMOR = {"helmet": "head", "chestplate": "chest", "leggings": "legs", "boots": "feet", "elytra": "chest"}
OFFHAND = {"shield"}
DEFAULT_RANKS = 3


def slots(types):
    result = set()
    for type_ in types:
        if type_ in ARMOR:
            result.add(ARMOR[type_])
        elif type_ in OFFHAND:
            result.add("hand")
        else:
            result.add("mainhand")
    if "hand" in result:
        result.discard("mainhand")
    return sorted(result)


def main():
    modifiers = json.loads(MODIFIERS.read_text(encoding="utf-8"))
    shutil.rmtree(ENCHANTMENTS, ignore_errors=True)
    shutil.rmtree(ITEM_TAGS, ignore_errors=True)
    ids = []
    for id_, modifier in modifiers.items():
        if not modifier["enabled"]:
            continue
        ranks = modifier.get("ranks", DEFAULT_RANKS)
        write(ITEM_TAGS / f"{id_}.json", {"values": [f"#primordial:modifier_types/{t}" for t in modifier["items"]]})
        write(ENCHANTMENTS / f"{id_}.json", {
            "anvil_cost": 2,
            "description": {"text": modifier["name"]},
            "effects": {},
            "max_cost": {"base": 35, "per_level_above_first": 10},
            "max_level": ranks,
            "min_cost": {"base": 5, "per_level_above_first": 10},
            "slots": slots(modifier["items"]),
            "supported_items": f"#primordial:enchantable/{id_}",
            "weight": modifier["weight"],
        })
        ids.append(f"primordial:{id_}")
    write(NON_TREASURE, {"replace": False, "values": ids})
    print(f"{len(ids)} enchantments")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


main()
