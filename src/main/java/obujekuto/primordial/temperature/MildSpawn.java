package obujekuto.primordial.temperature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import obujekuto.primordial.core.config.PrimordialConfig;

/** Where a new world's spawn goes: the nearest land to vanilla's choice whose biomes are neither cold nor hot. */
public final class MildSpawn {
	private static final int STEP = 128;
	/** The biomes this far to each side have to be mild too. */
	private static final int AROUND = 48;

	private MildSpawn() {
	}

	/** With no mild land within spawn_search_blocks, the mildest there is; with no land at all, vanilla's choice. */
	public static ChunkPos find(ChunkGenerator generator, RandomState randomState, LevelHeightAccessor heights, ChunkPos vanilla) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		NoiseBiomeResolver biomes = generator.getBiomeSource().createCachingResolver(randomState);
		ChunkPos mildest = vanilla;
		double least = Double.MAX_VALUE;
		for (BlockPos step : BlockPos.spiralAround(BlockPos.ZERO, config.spawnSearchBlocks() / STEP, Direction.EAST, Direction.SOUTH)) {
			int x = vanilla.getMiddleBlockX() + step.getX() * STEP;
			int z = vanilla.getMiddleBlockZ() + step.getZ() * STEP;
			int y = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, heights, randomState);
			if (y < generator.getSeaLevel()) {
				continue;
			}
			double off = off(biomes, x, y, z, config);
			for (Direction side : Direction.Plane.HORIZONTAL) {
				off = Math.max(off, off(biomes, x + side.getStepX() * AROUND, y, z + side.getStepZ() * AROUND, config));
			}
			if (off < least) {
				least = off;
				mildest = ChunkPos.containing(new BlockPos(x, y, z));
			}
			if (least == 0) {
				break;
			}
		}
		return mildest;
	}

	/** How many °C the biome is outside spawn_min_c to spawn_max_c; oceans are as bad as can be. */
	private static double off(NoiseBiomeResolver biomes, int x, int y, int z, TemperatureConfig config) {
		Holder<Biome> biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
		if (biome.is(BiomeTags.IS_OCEAN)) {
			return 1000;
		}
		Double listed = BodyTemperature.listed(biome);
		double temperature = listed != null ? listed : TemperatureModel.biome(biome.value().getBaseTemperature(), config);
		return Math.max(0, Math.max(config.spawnMinC() - temperature, temperature - config.spawnMaxC()));
	}
}
