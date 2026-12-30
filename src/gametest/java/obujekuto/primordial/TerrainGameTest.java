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
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.SavedDataStorage;
import obujekuto.primordial.core.config.ConfigLoader;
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

	/** Counts biomes over 25,600 × 25,600 blocks of two worlds. */
	@GameTest
	public void everyBiomeIsFindable(GameTestHelper helper) {
		var registries = helper.getLevel().registryAccess();
		var beta = BetaTerrain.generator(vanilla(helper), registries);
		Set<String> found = new HashSet<>();
		for (long seed : new long[] {1, 42}) {
			var state = RandomState.createForGenerator(registries.lookupOrThrow(Registries.NOISE), seed, beta, HEIGHT);
			var biomes = beta.getBiomeSource().createResolver(state.createClimateSampler(SamplerContext.builder().enableCaches().build()));
			for (int x = -12800; x < 12800; x += 160) {
				for (int z = -12800; z < 12800; z += 160) {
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
}
