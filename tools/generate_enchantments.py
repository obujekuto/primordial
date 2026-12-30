"""Writes the datapack enchantments: one for every item modifier, and a Primordial copy of every vanilla enchantment
on the Item modifiers sheet (Type Vanilla), so Primordial never changes vanilla's own enchantments.

Reads the exported defaults (src/main/resources/data/primordial/defaults/item_modifiers.json and vanilla_enchants.json,
from tools/export_defaults.py). Each modifier becomes data/primordial/enchantment/<id>.json, supporting every item in
#primordial:modifiable. Each copy becomes data/primordial/enchantment/<id>.json, copied from
vanilla's (same name, effects and items) with its exclusive set pointing at #primordial:exclusive_set/<set>, which holds
the copies and vanilla's own set, so the copies keep vanilla's exclusivity with each other and with the originals. Top
rank, weight, slots and ranked effects are set from the config when the server starts (ItemModifiers.register), and the
config decides which item types take each one.

The enchantment tags that pick new enchantments (#minecraft:non_treasure, treasure, on_random_loot, tradeable) are
replaced with vanilla's lists (read from the Minecraft jar) with each vanilla enchantment swapped for its Primordial
copy, plus every modifier; vanilla Protection and Fire Protection are swapped for Primordial's Melee
and Fire Protection. Tags that give an
enchantment behaviour (#minecraft:prevents_ice_melting, smelts_loot, ...) get the copies added.

    python tools/generate_enchantments.py [path to minecraft-merged.jar]
"""
import json
import pathlib
import shutil
import sys
import zipfile

RESOURCES = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
DEFAULTS = RESOURCES / "data/primordial/defaults"
ENCHANTMENTS = RESOURCES / "data/primordial/enchantment"
MODIFIABLE = RESOURCES / "data/primordial/tags/item/modifiable.json"
VANILLA_TAGS = RESOURCES / "data/minecraft/tags/enchantment"
EXCLUSIVE_SETS = RESOURCES / "data/primordial/tags/enchantment/exclusive_set"
JAR = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path.home() / ".gradle/caches/fabric-loom/26.4/minecraft-merged.jar"
# tags whose enchantments are offered anew: replaced, with each vanilla enchantment swapped for its copy
SWAPPED_TAGS = ["non_treasure", "treasure", "on_random_loot", "tradeable"]
# tags that give an enchantment behaviour: the copies join the vanilla originals
BEHAVIOUR_TAGS = ["prevents_bee_spawns_when_mining", "prevents_decorated_pot_shattering", "prevents_ice_melting",
                  "prevents_infested_spawns", "smelts_loot"]
# vanilla enchantments that become one of Primordial's own instead of a copy
REPLACED = {"minecraft:protection": "primordial:melee_protection", "minecraft:fire_protection": "primordial:fire_protection"}
# what Primordial's copies change from vanilla's own definitions
COPY_CHANGES = {
    # only more damage, no Slowness
    "bane_of_arthropods": lambda e: e["effects"].pop("minecraft:post_attack"),
    # Infinity and Mending go together
    "infinity": lambda e: e.pop("exclusive_set"),
    "power": lambda e: e.update(supported_items="#primordial:launchers"),
    "piercing": lambda e: e.update(supported_items="#primordial:launchers"),
}
# Primordial's own enchantments that share an exclusive set: an item holds one of each set. "armor" also has the copies
# of vanilla's protections.
EXCLUSIVE = {
    "armor": ["melee_protection", "fire_protection", "frost_protection", "poison_protection", "wither_protection", "resilient"],
    "insulation": ["insulated", "permeable"],
    "element": ["fire_aspect", "flame", "frostbitten", "venomous", "withering"],
    "sweep": ["sweeping_edge", "swift_strike"],
}
TYPES = ["helmet", "chestplate", "leggings", "boots", "elytra", "shield", "sword", "axe", "spear", "mace", "trident",
         "bow", "crossbow", "pickaxe", "shovel", "hoe", "fishing_rod", "wolf_armor"]


def main():
    modifiers = json.loads((DEFAULTS / "item_modifiers.json").read_text(encoding="utf-8"))
    copies = json.loads((DEFAULTS / "vanilla_enchants.json").read_text(encoding="utf-8"))
    shutil.rmtree(ENCHANTMENTS, ignore_errors=True)
    shutil.rmtree(EXCLUSIVE_SETS, ignore_errors=True)
    shutil.rmtree(RESOURCES / "data/primordial/tags/item/enchantable", ignore_errors=True)
    write(MODIFIABLE, {"values": [f"#primordial:modifier_types/{t}" for t in TYPES]})

    # vanilla id -> Primordial id, for every vanilla enchantment Primordial replaces
    swap = {f"minecraft:{id_}": f"primordial:{id_}" for id_ in copies} | REPLACED

    def swapped(values):
        out = []
        for value in values:
            value = swap.get(value, value)
            if value not in out:
                out.append(value)
        return out

    exclusive_sets = {}
    for id_, copy in copies.items():
        enchantment = json.loads(jar_text(f"data/minecraft/enchantment/{id_}.json"))
        COPY_CHANGES.get(id_, lambda e: None)(enchantment)
        vanilla_set = enchantment.get("exclusive_set")
        if isinstance(vanilla_set, str) and vanilla_set.startswith("#minecraft:"):
            name = vanilla_set.removeprefix("#minecraft:")
            exclusive_sets[name] = vanilla_set
            enchantment["exclusive_set"] = f"#primordial:{name}"
        elif own_set := next((name for name, members in EXCLUSIVE.items() if id_ in members), None):
            enchantment["exclusive_set"] = f"#primordial:exclusive_set/{own_set}"
        else:
            # no set of its own: only exclusive with the vanilla original
            enchantment["exclusive_set"] = f"minecraft:{id_}"
        enchantment["weight"] = copy["weight"]
        write(ENCHANTMENTS / f"{id_}.json", enchantment)
    for name, vanilla_set in exclusive_sets.items():
        values = swapped(json.loads(jar_text(f"data/minecraft/tags/enchantment/{name}.json"))["values"])
        values += [f"primordial:{id_}" for id_ in EXCLUSIVE.get(name.removeprefix("exclusive_set/"), []) if f"primordial:{id_}" not in values]
        write(RESOURCES / f"data/primordial/tags/enchantment/{name}.json", {"values": values + [vanilla_set]})
    for name in EXCLUSIVE.keys() - {"armor"}:
        write(EXCLUSIVE_SETS / f"{name}.json", {"values": [f"primordial:{id_}" for id_ in EXCLUSIVE[name]]
                                                + [f"minecraft:{id_}" for id_ in EXCLUSIVE[name] if id_ in copies]})

    for id_, modifier in modifiers.items():
        enchantment = {
            "anvil_cost": 2,
            "description": {"text": modifier["name"]},
            "effects": {},
            "max_cost": {"base": 21, "per_level_above_first": 10},
            "max_level": 10,
            "min_cost": {"base": 1, "per_level_above_first": 10},
            "slots": ["any"],
            "supported_items": "#primordial:modifiable",
            "weight": max(1, modifier["weight"]),
        }
        for name, members in EXCLUSIVE.items():
            if id_ in members:
                enchantment["exclusive_set"] = f"#primordial:exclusive_set/{name}"
        write(ENCHANTMENTS / f"{id_}.json", enchantment)

    # Curse of Sealing blocks new enchantments in code (Sealing.java); it is in no tag that hands enchantments out
    write(ENCHANTMENTS / "sealing_curse.json", {
        "anvil_cost": 8, "description": {"text": "Curse of Sealing"}, "effects": {},
        "max_cost": {"base": 50, "per_level_above_first": 0}, "max_level": 1, "min_cost": {"base": 25, "per_level_above_first": 0},
        "slots": ["any"], "supported_items": "#minecraft:enchantable/vanishing", "weight": 1})
    write(VANILLA_TAGS / "curse.json", {"replace": False, "values": ["primordial:sealing_curse"]})

    for tag in SWAPPED_TAGS:
        values = swapped(vanilla_tag(tag))
        if tag == "non_treasure":
            values += [f"primordial:{id_}" for id_ in modifiers if f"primordial:{id_}" not in values]
        write(VANILLA_TAGS / f"{tag}.json", {"replace": True, "values": values})
    for tag in BEHAVIOUR_TAGS:
        write(VANILLA_TAGS / f"{tag}.json", {"replace": False, "values": [swap[v] for v in vanilla_tag(tag) if v in swap]})
    # the client lists enchantments in this tag in its order: the copies where vanilla has the originals, then the
    # modifiers alphabetically, as their lore lines are
    order = [swap[v] for v in vanilla_tag("tooltip_order") if v in swap and v not in REPLACED]
    write(VANILLA_TAGS / "tooltip_order.json", {"replace": False, "values": ["primordial:sealing_curse"] + order + [f"primordial:{id_}" for id_ in sorted(modifiers)]})
    print(f"{len(modifiers)} enchantments, {len(copies)} copies of vanilla's")


def vanilla_tag(name):
    return json.loads(jar_text(f"data/minecraft/tags/enchantment/{name}.json"))["values"]


def jar_text(path):
    with zipfile.ZipFile(JAR) as jar:
        return jar.read(path).decode("utf-8")


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8", newline="\n")


main()
