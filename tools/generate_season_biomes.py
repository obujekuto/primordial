"""Generates the seasonal biome variants from the vanilla biome files.

For each temperate biome below it writes primordial:<biome>_spring, _autumn and _winter (summer is the base biome),
adds the variants to every vanilla biome tag that lists the base biome, and makes the Adventuring Time advancement
accept any variant. Run it after a Minecraft update:

    python tools/generate_season_biomes.py [path to minecraft-merged.jar]
"""
import copy
import json
import pathlib
import sys
import zipfile

JAR = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path.home() / ".gradle/caches/fabric-loom/26.4/minecraft-merged.jar"
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data"

BIOMES = [
    "plains", "sunflower_plains", "meadow", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest",
    "dark_forest", "taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "swamp", "river",
    "windswept_hills", "windswept_forest", "windswept_gravelly_hills",
]
# Season -> changes to the biome. Winter's temperature makes vanilla snow fall, settle and freeze water.
SEASONS = {
    "spring": {"effects": {"grass_color": "#7fcc4f", "foliage_color": "#5fbf3a"}},
    "autumn": {"effects": {"grass_color": "#a8a24e", "foliage_color": "#d4882c"}},
    "winter": {"temperature": -0.5, "effects": {"grass_color": "#9fab98", "foliage_color": "#8a977f"}},
}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


def main():
    with zipfile.ZipFile(JAR) as jar:
        read = lambda name: json.loads(jar.read(name))
        for biome in BIOMES:
            base = read(f"data/minecraft/worldgen/biome/{biome}.json")
            for season, changes in SEASONS.items():
                variant = copy.deepcopy(base)
                variant["effects"].update(changes["effects"])
                if "temperature" in changes:
                    variant["temperature"] = changes["temperature"]
                    variant["has_precipitation"] = True
                write(OUT / f"primordial/worldgen/biome/{biome}_{season}.json", variant)

        variants = {f"minecraft:{b}": [f"primordial:{b}_{s}" for s in SEASONS] for b in BIOMES}
        tags = 0
        prefix = "data/minecraft/tags/worldgen/biome/"
        for name in jar.namelist():
            if name.startswith(prefix) and name.endswith(".json"):
                values = read(name)["values"]
                added = [v for value in values if isinstance(value, str) for v in variants.get(value, [])]
                if added:
                    write(OUT / "minecraft/tags/worldgen/biome" / name[len(prefix):], {"replace": False, "values": added})
                    tags += 1

        advancement = read("data/minecraft/advancement/adventure/adventuring_time.json")
        for criterion in advancement["criteria"].values():
            location = criterion["conditions"]["player"]["predicate"]["minecraft:location"]
            if location["biomes"] in variants:
                location["biomes"] = [location["biomes"], *variants[location["biomes"]]]
        write(OUT / "minecraft/advancement/adventure/adventuring_time.json", advancement)
    print(f"{len(BIOMES) * len(SEASONS)} variants, {tags} tags")


main()
