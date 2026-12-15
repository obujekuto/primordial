package obujekuto.primordial.season;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Winter arrives before the first snowfall and leaves in spring: in seasonal biomes around players, a few random
 * columns a tick get a snow layer or freeze over in winter, and lose their snow layer or ice the rest of the year.
 * Snow and ice placed by players never melt.
 */
public final class SeasonalSnow {
	private static final int COLUMNS_PER_PLAYER = 8;
	private static final int RADIUS = 64;

	private SeasonalSnow() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			Season season = Seasons.current(level);
			if (season == null) {
				return;
			}
			RandomSource random = level.getRandom();
			for (ServerPlayer player : level.players()) {
				for (int i = 0; i < COLUMNS_PER_PLAYER; i++) {
					int x = player.getBlockX() + random.nextInt(2 * RADIUS + 1) - RADIUS;
					int z = player.getBlockZ() + random.nextInt(2 * RADIUS + 1) - RADIUS;
					if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) != null) {
						update(level, new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z), season == Season.WINTER);
					}
				}
			}
		});
	}

	/** One column, given the first free block above its surface: snow or freeze it in winter, thaw it otherwise. */
	public static void update(ServerLevel level, BlockPos above, boolean winter) {
		if (!SeasonalBiomes.isSeasonal(level.getBiome(above))) {
			return;
		}
		BlockPos surface = above.below();
		BlockState top = level.getBlockState(surface);
		if (winter) {
			if (top.is(Blocks.WATER) && top.getFluidState().isSource()) {
				level.setBlockAndUpdate(surface, Blocks.ICE.defaultBlockState());
			} else if (level.getBlockState(above).isAir() && Blocks.SNOW.defaultBlockState().canSurvive(level, above)) {
				level.setBlockAndUpdate(above, Blocks.SNOW.defaultBlockState());
			}
			return;
		}
		BlockState over = level.getBlockState(above);
		if (over.is(Blocks.SNOW) && !placedByPlayer(level, above)) {
			level.removeBlock(above, false);
		} else if (top.is(Blocks.ICE) && !placedByPlayer(level, surface)) {
			level.setBlockAndUpdate(surface, Blocks.WATER.defaultBlockState());
		}
	}

	/** Remembers snow or ice a player placed, so it never melts. */
	public static void placed(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.is(Blocks.SNOW) || state.is(Blocks.ICE)) {
			LevelChunk chunk = level.getChunkAt(pos);
			List<Long> placed = new ArrayList<>(chunk.getAttachedOrElse(PrimordialData.PLACED_SNOW, List.of()));
			placed.add(pos.asLong());
			chunk.setAttached(PrimordialData.PLACED_SNOW, List.copyOf(placed));
			chunk.markUnsaved();
		}
	}

	private static boolean placedByPlayer(ServerLevel level, BlockPos pos) {
		return level.getChunkAt(pos).getAttachedOrElse(PrimordialData.PLACED_SNOW, List.of()).contains(pos.asLong());
	}
}
