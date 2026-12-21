package obujekuto.primordial.season;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Snow and ice melt where it's too warm to snow: in seasonal biomes around players whose season variant rains, a few
 * random columns a tick lose their snow layer or surface ice, four times as many in rain. Snow comes from vanilla
 * snowfall in the variants cold enough for it. Snow and ice placed by players never melt.
 */
public final class SeasonalSnow {
	private static final int COLUMNS_PER_PLAYER = 8;
	private static final int RADIUS = 64;
	/** Rain melts snow and ice this many times faster. */
	private static final int RAIN_THAW = 4;

	private SeasonalSnow() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			Season season = Seasons.current(level);
			if (season == null || !server.tickRateManager().runsNormally()) {
				return;
			}
			RandomSource random = level.getRandom();
			int columns = level.isRaining() ? COLUMNS_PER_PLAYER * RAIN_THAW : COLUMNS_PER_PLAYER;
			for (ServerPlayer player : level.players()) {
				for (int i = 0; i < columns; i++) {
					int x = player.getBlockX() + random.nextInt(2 * RADIUS + 1) - RADIUS;
					int z = player.getBlockZ() + random.nextInt(2 * RADIUS + 1) - RADIUS;
					if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
						thaw(level, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z));
					}
				}
			}
		});
	}

	/** One column, given the first free block above its surface: its snow layer or surface ice melts. */
	public static void thaw(ServerLevel level, BlockPos above) {
		Holder<Biome> biome = level.getBiome(above);
		if (!SeasonalBiomes.isSeasonal(biome) || biome.value().coldEnoughToSnow(above, level.getSeaLevel())) {
			return;
		}
		BlockPos surface = above.below();
		BlockState top = level.getBlockState(surface);
		BlockState over = level.getBlockState(above);
		if (over.is(Blocks.SNOW) && !placedByPlayer(level, above)) {
			level.removeBlock(above, false);
		} else if (top.is(Blocks.ICE) && !placedByPlayer(level, surface)) {
			level.setBlockAndUpdate(surface, Blocks.WATER.defaultBlockState());
		}
	}

	/** Remembers snow or ice a player placed, so it never melts; forgets placed blocks that are gone. */
	public static void placed(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.is(Blocks.SNOW) || state.is(Blocks.ICE)) {
			LevelChunk chunk = level.getChunkAt(pos);
			LongOpenHashSet placed = chunk.getAttachedOrCreate(PrimordialData.PLACED_SNOW, LongOpenHashSet::new);
			BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
			placed.removeIf(packed -> {
				BlockState there = chunk.getBlockState(at.set(packed));
				return !there.is(Blocks.SNOW) && !there.is(Blocks.ICE);
			});
			placed.add(pos.asLong());
			chunk.markUnsaved();
		}
	}

	private static boolean placedByPlayer(ServerLevel level, BlockPos pos) {
		LongOpenHashSet placed = level.getChunkAt(pos).getAttached(PrimordialData.PLACED_SNOW);
		return placed != null && placed.contains(pos.asLong());
	}
}
