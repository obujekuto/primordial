package obujekuto.primordial;

import com.google.gson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.SavedDataStorage;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.temperature.MildSpawn;
import obujekuto.primordial.terrain.BetaTerrain;

public class TerrainGameTest {
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-64, 384);

	private static NoiseBasedChunkGenerator vanilla(GameTestHelper helper) {
		return (NoiseBasedChunkGenerator) helper.getLevel().registryAccess().getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions().overworld();
	}

	@GameTest
	public void onlyNewWorldsGetBetaTerrain(GameTestHelper helper) throws Exception {
		var server = helper.getLevel().getServer();
		var registries = server.registryAccess();
		var overworld = new LevelStem(registries.getOrThrow(BuiltinDimensionTypes.OVERWORLD), vanilla(helper));
		Path folder = Files.createTempDirectory("primordial-terrain");
		try (var newWorld = new SavedDataStorage(folder.resolve("new"), server.getFixerUpper(), registries);
				var oldWorld = new SavedDataStorage(folder.resolve("old"), server.getFixerUpper(), registries)) {
			helper.assertTrue(BetaTerrain.isBeta(BetaTerrain.overworld(overworld, registries, newWorld, true).generator()), Component.literal("new world"));
			helper.assertTrue(BetaTerrain.isBeta(BetaTerrain.overworld(overworld, registries, newWorld, false).generator()), Component.literal("new world, started again"));
			ConfigLoader.change(Primordial.configDir(), "world", "beta_terrain", new JsonPrimitive(false));
			helper.assertTrue(BetaTerrain.overworld(overworld, registries, newWorld, false) == overworld, Component.literal("turned off"));
			ConfigLoader.change(Primordial.configDir(), "world", "beta_terrain", new JsonPrimitive(true));
			helper.assertTrue(BetaTerrain.isBeta(BetaTerrain.overworld(overworld, registries, newWorld, false).generator()), Component.literal("turned on again"));
			helper.assertTrue(BetaTerrain.overworld(overworld, registries, oldWorld, false) == overworld, Component.literal("world older than the mod"));
			helper.assertTrue(BetaTerrain.overworld(overworld, registries, oldWorld, false) == overworld, Component.literal("older world, started again"));
		}
		helper.succeed();
	}

	/** New worlds, with Beta terrain and without, start on land between the config's temperatures. */
	@GameTest
	public void newWorldsSpawnInMildBiomes(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var config = PrimordialConfig.get().temperature();
		for (var generator : List.of(BetaTerrain.generator(vanilla(helper), registries), vanilla(helper))) {
			int moved = 0;
			for (long seed = 1; seed <= 20; seed++) {
				var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), seed, generator, HEIGHT);
				var origin = generator.getOrigin(state);
				var spawn = MildSpawn.find(generator, state, HEIGHT, origin);
				int x = spawn.getMiddleBlockX();
				int z = spawn.getMiddleBlockZ();
				int y = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, HEIGHT, state);
				String biome = generator.getBiomeSource().createCachingResolver(state).getNoiseBiome(x >> 2, y >> 2, z >> 2).getRegisteredName();
				double temperature = PrimordialConfig.get().biomes().get(biome);
				moved += spawn.equals(origin) ? 0 : 1;
				helper.assertTrue(y >= generator.getSeaLevel(), Component.literal("seed " + seed + " on land, got Y " + y));
				helper.assertTrue(temperature >= config.spawnMinC() && temperature <= config.spawnMaxC(), Component.literal("seed " + seed + ": " + biome));
			}
			helper.assertTrue(moved > 0, Component.literal("vanilla's own choice isn't always mild"));
		}
		helper.succeed();
	}

	/** Counts biomes over 12,800 × 12,800 blocks of eight worlds. */
	@GameTest
	public void everyBiomeIsFindable(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		Set<String> found = new HashSet<>();
		for (long seed = 1; seed <= 8; seed++) {
			var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), seed, beta, HEIGHT);
			var biomes = beta.getBiomeSource().createResolver(state.createClimateSampler(SamplerContext.builder().enableCaches().build()));
			for (int x = -6400; x < 6400; x += 160) {
				for (int z = -6400; z < 6400; z += 160) {
					for (int y : List.of(160, 0, -40)) {
						found.add(biomes.getNoiseBiome(x >> 2, y >> 2, z >> 2).getRegisteredName());
					}
				}
			}
		}
		Set<String> missing = new TreeSet<>();
		beta.getBiomeSource().possibleBiomes().forEach(biome -> missing.add(biome.getRegisteredName()));
		missing.removeAll(found);
		helper.assertTrue(missing.isEmpty(), Component.literal("missing: " + missing));
		helper.succeed();
	}

	/** Beta land is low: mostly within 20 blocks of the sea, and never above Y 128. */
	@GameTest
	public void landHasBetaHeights(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 42, beta, HEIGHT);
		int land = 0;
		int low = 0;
		for (int i = 0; i < 400; i++) {
			var pos = new BlockPos(i % 20 * 400, 0, i / 20 * 400);
			int top = beta.getBaseColumn(pos.getX(), pos.getZ(), HEIGHT, state).findTopSolidBlockY();
			helper.assertTrue(top > 0 && top < 128, Component.literal("ground at Y " + top + " at " + pos.toShortString()));
			if (top >= 62) {
				land++;
				if (top < 83) {
					low++;
				}
			}
		}
		helper.assertTrue(land > 200 && land < 340, Component.literal("land in " + land + " of 400 spots"));
		helper.assertTrue(low > land * 0.8, Component.literal("low land in " + low + " of " + land));
		helper.succeed();
	}

	/** X, Z and ground height read from the Beta 1.7.3 client's own terrain for seed 42. */
	private static final int[][] BETA_GROUND = {{-592, -2176, 67}, {-624, -1904, 68}, {-608, -1632, 85}, {-592, -1360, 79}, {-624, -1088, 63}, {-608, -816, 66}, {-592, -544, 62}, {-624, -272, 62}, {-624, 544, 71}, {-608, 816, 70}, {-592, 1088, 75}, {-608, 1632, 71}, {-592, 1904, 62}};

	@GameTest
	public void seedsGiveBetasLand(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 42, beta, HEIGHT);
		for (int[] ground : BETA_GROUND) {
			int top = beta.getBaseColumn(ground[0], ground[1], HEIGHT, state).findTopSolidBlockY();
			helper.assertTrue(Math.abs(top - ground[2]) <= 1, Component.literal("ground at Y " + top + " instead of " + ground[2] + " at " + ground[0] + ", " + ground[1]));
		}
		helper.succeed();
	}

	/** Both spots are water: one in a sea about 1,000 blocks wide, one in a small bay. */
	@GameTest
	public void onlyLargeSeasAreOcean(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 42, beta, HEIGHT);
		var biomes = beta.getBiomeSource().createCachingResolver(state);
		helper.assertTrue(biomes.getNoiseBiome(-750 >> 2, 15, -700 >> 2).is(BiomeTags.IS_DEEP_OCEAN), Component.literal("large sea is deep ocean"));
		helper.assertTrue(biomes.getNoiseBiome(-1600 >> 2, 15, -1650 >> 2).is(BiomeTags.IS_RIVER), Component.literal("small bay is river"));
		helper.succeed();
	}

	/** Looks around an island in seed 7 whose sea also has mainland coasts. */
	@GameTest
	public void mushroomFieldsAreWholeIslands(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 7, beta, HEIGHT);
		var biomes = beta.getBiomeSource().createCachingResolver(state);
		var height = state.samplersWithContext(SamplerContext.builder().enableCaches().build());
		var ground = registries.lookupOrThrow(Registries.DENSITY_FUNCTION).getValue(Primordial.id("beta/height"));
		int size = 140;
		boolean[][] land = new boolean[size][size];
		boolean[][] mushroom = new boolean[size][size];
		int fields = 0;
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				int blockX = 3600 + x * 8;
				int blockZ = 200 + z * 8;
				land[x][z] = height.sampleValue(ground, blockX, 0, blockZ) >= 62;
				mushroom[x][z] = biomes.getNoiseBiome(blockX >> 2, 15, blockZ >> 2).is(Biomes.MUSHROOM_FIELDS);
				fields += mushroom[x][z] ? 1 : 0;
				for (int[] near : new int[][] {{x - 1, z}, {x, z - 1}}) {
					if (near[0] >= 0 && near[1] >= 0 && land[x][z] && land[near[0]][near[1]]) {
						helper.assertTrue(mushroom[x][z] == mushroom[near[0]][near[1]], Component.literal("mushroom fields border other land at " + blockX + ", " + blockZ));
					}
				}
			}
		}
		helper.assertTrue(fields > 0, Component.literal("no mushroom fields"));
		helper.succeed();
	}

	/** A monument clears its square up to the surface, so shallows next to it would show straight walls. */
	@GameTest
	public void monumentsStandInDeepWater(GameTestHelper helper) {
		var level = helper.getLevel();
		var registries = level.registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), 42, beta, HEIGHT);
		var climate = state.createClimateSampler(SamplerContext.builder().enableCaches().build());
		var monument = registries.getOrThrow(BuiltinStructures.OCEAN_MONUMENT);
		int found = 0;
		for (int x = -96; x <= 96; x += 12) {
			for (int z = -96; z <= 96; z += 12) {
				var start = monument.value().generate(monument, level.dimension(), registries, beta, beta.getBiomeSource(), climate, state,
						level.getStructureTemplateManager(), 42, new ChunkPos(x, z), HEIGHT, monument.value().biomes()::contains);
				if (start == null) {
					continue;
				}
				found++;
				var box = start.getBoundingBox();
				for (int side = 0; side <= 56; side += 8) {
					for (int[] rim : new int[][] {{side, -1}, {side, 58}, {-1, side}, {58, side}}) {
						int floor = beta.getBaseColumn(box.minX() + rim[0], box.minZ() + rim[1], HEIGHT, state).findTopSolidBlockY();
						helper.assertTrue(floor < 55, Component.literal("sea floor at Y " + floor + " beside the monument at " + box.getCenter().toShortString()));
					}
				}
			}
		}
		helper.assertTrue(found > 0, Component.literal("no monument in seed 42"));
		helper.succeed();
	}
}
