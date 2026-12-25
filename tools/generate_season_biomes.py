"""Generates the seasonal biome variants from the vanilla biome files.

For each temperate biome below it writes primordial:<biome>_spring, _autumn and _winter (summer is the base biome),
adds the variants to every vanilla biome tag that lists the base biome, and makes vanilla data that names a base biome
(advancements, wolf coats, camp chests) accept any variant. A variant snows when its season's night is 0 °C or colder: the biome's temperature (biomes.json)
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
    "windswept_hills", "windswept_forest", "windswept_gravelly_hills", "cherry_grove", "pale_garden", "dappled_forest",
    "stony_shore",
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
    **{f"{biome}_spring": COLD_SPRING for biome in BIOMES if "taiga" in biome or "windswept" in biome or biome == "stony_shore"},
    "swamp_spring": {"foliage_color": "#6b8238"},
    "swamp_autumn": {"grass_color": "#857a3c", "foliage_color": "#a0702c", "grass_color_modifier": "none"},
    "swamp_winter": {"grass_color": "#8b907a", "foliage_color": "#7d8068", "grass_color_modifier": "none"},
    # these have one look all their own, so they keep vanilla's colors in spring (Dappled Forest in autumn too)
    "cherry_grove_spring": {},
    "cherry_grove_autumn": {"grass_color": "#c4b455", "foliage_color": "#d4a03c"},
    "cherry_grove_winter": {"grass_color": "#a9b494", "foliage_color": "#98a57f"},
    "pale_garden_spring": {},
    "pale_garden_autumn": {"grass_color": "#857f6c", "foliage_color": "#938a70"},
    "pale_garden_winter": {"grass_color": "#868c86", "foliage_color": "#8a8e84"},
    "dappled_forest_spring": {},
    "dappled_forest_autumn": {},
    "dappled_forest_winter": {"grass_color": "#b08466", "foliage_color": "#b8905f"},
}
# 1 °C too warm by the rule, but cherry groves lie high (mostly Y 95 to 127), next to meadows that snow
SNOWS_ANYWAY = {"cherry_grove_winter"}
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
                if celsius[f"minecraft:{biome}"] + temperature[offset] + temperature["env_night"] <= 0 or f"{biome}_{season}" in SNOWS_ANYWAY:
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

        def accept_variants(node):
            """Adds the variants wherever a biome condition names a base biome; true if any did."""
            if isinstance(node, list):
                return any([accept_variants(child) for child in node])
            if not isinstance(node, dict):
                return False
            changed = any([accept_variants(child) for child in node.values()])
            if isinstance(node.get("biomes"), str) and node["biomes"] in variants:
                node["biomes"] = [node["biomes"], *variants[node["biomes"]]]
                return True
            return changed

        overrides = []
        for name in jar.namelist():
            path = name.removeprefix("data/minecraft/")
            if path != name and name.endswith(".json") and not path.startswith(("tags/", "worldgen/", "datapacks/")):
                data = read(name)
                if accept_variants(data):
                    write(OUT / "minecraft" / path, data)
                    overrides.append(path)
    print(f"{len(BIOMES) * len(SEASONS)} variants, {tags} tags; snowing: {', '.join(snowing)}; overrides: {', '.join(overrides)}")


main()
