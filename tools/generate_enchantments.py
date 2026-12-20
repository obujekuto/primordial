"""Writes a datapack enchantment for every item modifier, so modifiers show and work as vanilla enchantments.

Reads the exported defaults (src/main/resources/data/primordial/defaults/item_modifiers.json, from
tools/export_defaults.py). Each modifier becomes data/primordial/enchantment/<id>.json, supporting every item in
#primordial:modifiable and joining #minecraft:non_treasure, so enchanting tables, villagers and loot offer it like a
vanilla enchantment. Top rank, weight, slots and attribute effects are set from the config when the server starts
(ItemModifiers.register), and the config decides which item types take each one.

#minecraft:non_treasure is replaced with vanilla's list (read from the Minecraft jar) minus vanilla Fire Protection,
which Primordial's own Fire Protection replaces, plus every modifier. Vanilla loot that names vanilla Fire Protection
(trial chamber armor) is copied with Primordial's instead. Retired modifiers keep an enchantment so items
that have them still load; nothing offers them any more.

    python tools/generate_enchantments.py [path to minecraft-merged.jar]
"""
import json
import pathlib
import shutil
import sys
import zipfile

RESOURCES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
MODIFIERS = RESOURCES / "data/primordial/defaults/item_modifiers.json"
ENCHANTMENTS = RESOURCES / "data/primordial/enchantment"
MODIFIABLE = RESOURCES / "data/primordial/tags/item/modifiable.json"
NON_TREASURE = RESOURCES / "data/minecraft/tags/enchantment/non_treasure.json"
# the client lists enchantments in this tag in its order; lore lines follow the same (alphabetical) order
TOOLTIP_ORDER = RESOURCES / "data/minecraft/tags/enchantment/tooltip_order.json"
JAR = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path.home() / ".gradle/caches/fabric-loom/26.4/minecraft-merged.jar"
REPLACED_VANILLA = ["minecraft:fire_protection"]
# vanilla data that names a replaced enchantment directly: trial chamber mobs' armor
REPLACED_IN = ["data/minecraft/loot_table/equipment/trial_chamber.json"]
RETIRED = ["breathable", "hasty"]
TYPES = ["helmet", "chestplate", "leggings", "boots", "elytra", "shield", "sword", "axe", "spear", "mace", "trident",
         "bow", "crossbow", "pickaxe", "shovel", "hoe", "fishing_rod", "wolf_armor"]


def main():
    modifiers = json.loads(MODIFIERS.read_text(encoding="utf-8"))
    shutil.rmtree(ENCHANTMENTS, ignore_errors=True)
    shutil.rmtree(RESOURCES / "data/primordial/tags/item/enchantable", ignore_errors=True)
    write(MODIFIABLE, {"values": [f"#primordial:modifier_types/{t}" for t in TYPES]})
    retired = {id_: {"name": id_.replace("_", " ").title(), "weight": 1} for id_ in RETIRED}
    for id_, modifier in {**modifiers, **retired}.items():
        write(ENCHANTMENTS / f"{id_}.json", {
            "anvil_cost": 2,
            "description": {"text": modifier["name"]},
            "effects": {},
            "max_cost": {"base": 21, "per_level_above_first": 10},
            "max_level": 10,
            "min_cost": {"base": 1, "per_level_above_first": 10},
            "slots": ["any"],
            "supported_items": "#primordial:modifiable",
            "weight": max(1, modifier["weight"]),
        })
    vanilla = json.loads(jar_text("data/minecraft/tags/enchantment/non_treasure.json"))["values"]
    write(NON_TREASURE, {"replace": True, "values": [v for v in vanilla if v not in REPLACED_VANILLA]
                                                   + [f"primordial:{id_}" for id_ in modifiers]})
    # loot that names vanilla Fire Protection gets Primordial's instead
    for path in REPLACED_IN:
        text = jar_text(path)
        for vanilla in REPLACED_VANILLA:
            text = text.replace(f'"{vanilla}"', f'"primordial:{vanilla.split(":")[1]}"')
        (RESOURCES / path).parent.mkdir(parents=True, exist_ok=True)
        (RESOURCES / path).write_text(text, encoding="utf-8", newline="\n")
    write(TOOLTIP_ORDER, {"replace": False, "values": [f"primordial:{id_}" for id_ in sorted(modifiers)]})
    print(f"{len(modifiers)} enchantments")


def jar_text(path):
    with zipfile.ZipFile(JAR) as jar:
        return jar.read(path).decode("utf-8")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8", newline="\n")


main()
