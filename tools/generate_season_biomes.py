"""Generates the seasonal biome variants from the vanilla biome files.

For each temperate biome below it writes primordial:<biome>_spring, _autumn and _winter (summer is the base biome),
adds the variants to every vanilla biome tag that lists the base biome, and makes the Adventuring Time advancement
accept any variant. A variant snows when its season's night is 0 °C or colder: the biome's temperature (biomes.json)
plus the season's offset and the night's (temperature.json); otherwise it rains. Run it after a Minecraft update or a
change to those temperatures:

    python tools/generate_season_biomes.py [path to minecraft-merged.jar]
"""
import copy
import json
import pathlib
import sys
import zipfile

JAR = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path.home() / ".gradle/caches/fabric-loom/26.4/minecraft-merged.jar"
OUT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data"
DEFAULTS = OUT / "primordial/defaults"

BIOMES = [
    "plains", "sunflower_plains", "meadow", "forest", "flower_forest", "birch_forest", "old_growth_birch_forest",
    "dark_forest", "taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "swamp", "river",
    "windswept_hills", "windswept_forest", "windswept_gravelly_hills",
]
# Season -> its temperature offset key and grass and foliage colors
SEASONS = {
    "spring": ("env_spring_autumn", {"grass_color": "#7fcc4f", "foliage_color": "#5fbf3a"}),
    "autumn": ("env_spring_autumn", {"grass_color": "#a8a24e", "foliage_color": "#d4882c"}),
    "winter": ("env_winter", {"grass_color": "#9fab98", "foliage_color": "#8a977f"}),
}
# Biomes whose own look a season's colors would clash with. Vanilla's swamp grass modifier ignores grass_color, so
# seasons that recolor swamp grass turn it off
COLD_SPRING = {"grass_color": "#83c16a", "foliage_color": "#64b151"}
OVERRIDES = {
    **{f"{biome}_spring": COLD_SPRING for biome in BIOMES if "taiga" in biome or "windswept" in biome},
    "swamp_spring": {"foliage_color": "#6b8238"},
    "swamp_autumn": {"grass_color": "#857a3c", "foliage_color": "#a0702c", "grass_color_modifier": "none"},
    "swamp_winter": {"grass_color": "#8b907a", "foliage_color": "#7d8068", "grass_color_modifier": "none"},
}
# A vanilla temperature this low makes snow fall, settle and freeze water
SNOWING = -0.5


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent="\t") + "\n", encoding="utf-8")


def main():
    celsius = json.loads((DEFAULTS / "biomes.json").read_text(encoding="utf-8"))
    temperature = json.loads((DEFAULTS / "temperature.json").read_text(encoding="utf-8"))
    snowing = []
    with zipfile.ZipFile(JAR) as jar:
        read = lambda name: json.loads(jar.read(name))
        for biome in BIOMES:
            base = read(f"data/minecraft/worldgen/biome/{biome}.json")
            for season, (offset, colors) in SEASONS.items():
                variant = copy.deepcopy(base)
                variant["effects"].update(OVERRIDES.get(f"{biome}_{season}", colors))
                if celsius[f"minecraft:{biome}"] + temperature[offset] + temperature["env_night"] <= 0:
                    variant["temperature"] = SNOWING
                    variant["has_precipitation"] = True
                    snowing.append(f"{biome}_{season}")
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
    print(f"{len(BIOMES) * len(SEASONS)} variants, {tags} tags; snowing: {', '.join(snowing)}")


main()
