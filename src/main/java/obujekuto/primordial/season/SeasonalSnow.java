package obujekuto.primordial.season;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Snow and ice come and go within one downfall in seasonal biomes: where the season's variant snows they spread several
 * times faster than vanilla's, and where it rains they melt. Snow buries grass under two or three layers, and the thaw
 * puts the same plants back. Snow and ice placed by players never melt. Chunks that were unloaded meanwhile catch up
 * before players see them.
 */
public final class SeasonalSnow {
	/** Plants that snow buries. */
	private static final TagKey<Block> BURIED_BY_SNOW = TagKey.create(Registries.BLOCK, Primordial.id("buried_by_snow"));
	/** Each chunk changes this rarely, many columns at once: every change makes clients redraw that part of the chunk. */
	private static final int TICKS_BETWEEN = 32;
	/** Columns of the chunk's 256 done each time: snowfall covers 99% in about 4 minutes, rain clears 99% in about 1. */
	private static final int SNOWFALL_COLUMNS = 8;
	private static final int RAIN_COLUMNS = 32;
	private static final int CLEAR_THAW_COLUMNS = 4;
	/** A downfall this long has covered or cleared the chunks it fell on. */
	private static final int FULL_DOWNFALL_TICKS = 4800;
	/** This long into a season its dry thaw is done too. */
	private static final int THAWED_TICKS = 12000;
	private static int rainTicks;

	private SeasonalSnow() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ServerLevel level = server.overworld();
			if (!level.isRaining()) {
				rainTicks = 0;
			} else if (server.tickRateManager().runsNormally() && ++rainTicks == FULL_DOWNFALL_TICKS) {
				level.setAttached(PrimordialData.LAST_DOWNFALL, level.getOverworldClockTime());
			}
		});
	}

	/** Brings a chunk up to date if it missed a downfall or the start of a season; also just before players first get it. */
	public static void catchUp(ServerLevel level, LevelChunk chunk) {
		if (level.dimension() == Level.OVERWORLD && Seasons.current(level) != null && SeasonalBiomes.isSeasonal(chunk)) {
			catchUp(level, chunk, level.getOverworldClockTime(), level.getAttachedOrElse(PrimordialData.LAST_DOWNFALL, -1L));
		}
	}

	/** Times are overworld clock times; a last downfall of -1 is none yet, and one after now is from before the clock was set back. */
	public static void catchUp(ServerLevel level, LevelChunk chunk, long now, long lastDownfall) {
		int seasonDays = PrimordialConfig.get().seasons().seasonDays();
		long seasonTicks = seasonDays * 24000L;
		long seasonStart = now - now % seasonTicks;
		long downfall = lastDownfall > now ? -1 : lastDownfall;
		long latest = Math.max(downfall, now >= seasonStart + THAWED_TICKS ? seasonStart + THAWED_TICKS : -1);
		long stamp = chunk.getAttachedOrElse(PrimordialData.SNOW_UP_TO, -1L);
		if (stamp == latest) {
			return;
		}
		chunk.setAttached(PrimordialData.SNOW_UP_TO, latest);
		long upTo = stamp > now ? -1 : stamp;
		Season season = Season.of(now / 24000, seasonDays);
		for (int i = 0; i < 256; i++) {
			int x = chunk.getPos().getMinBlockX() + (i & 15);
			int z = chunk.getPos().getMinBlockZ() + (i >> 4);
			BlockPos above = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
			Holder<Biome> biome = level.getBiome(above);
			if (!SeasonalBiomes.isSeasonal(biome)) {
				continue;
			}
			if (!biome.value().coldEnoughToSnow(above, level.getSeaLevel())) {
				thaw(level, above);
				continue;
			}
			// the cold may have begun seasons ago: taigas snow from autumn to spring, high peaks all year
			long coldSince = seasonStart;
			Season before = season.previous();
			while (before != season && SeasonalBiomes.inSeason(biome, before).value().coldEnoughToSnow(above, level.getSeaLevel())) {
				coldSince -= seasonTicks;
				before = before.previous();
			}
			if (downfall >= 0 && (downfall >= coldSince || before == season)) {
				snow(level, above);
			} else if (upTo < coldSince && before != season) {
				thaw(level, above);
			}
		}
	}

	/** Every tick of a chunk near players. */
	public static void tick(ServerLevel level, LevelChunk chunk) {
		RandomSource random = level.getRandom();
		if (random.nextInt(TICKS_BETWEEN) != 0 || level.dimension() != Level.OVERWORLD || Seasons.current(level) == null
				|| !SeasonalBiomes.isSeasonal(chunk)) {
			return;
		}
		catchUp(level, chunk);
		boolean raining = level.isRaining();
		for (int i = 0; i < (raining ? RAIN_COLUMNS : CLEAR_THAW_COLUMNS); i++) {
			int x = chunk.getPos().getMinBlockX() + random.nextInt(16);
			int z = chunk.getPos().getMinBlockZ() + random.nextInt(16);
			BlockPos above = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
			Holder<Biome> biome = level.getBiome(above);
			if (!SeasonalBiomes.isSeasonal(biome)) {
				continue;
			}
			if (!biome.value().coldEnoughToSnow(above, level.getSeaLevel())) {
				thaw(level, above);
			} else if (raining && i < SNOWFALL_COLUMNS) {
				snow(level, above);
			}
		}
	}

	/** One column in snowfall, given the first free block above its surface: open water freezes, or snow covers the ground. */
	public static void snow(ServerLevel level, BlockPos above) {
		Biome biome = level.getBiome(above).value();
		if (biome.shouldFreeze(level, above.below(), false)) {
			level.setBlockAndUpdate(above.below(), Blocks.ICE.defaultBlockState());
		}
		if (level.getGameRules().get(GameRules.MAX_SNOW_ACCUMULATION_HEIGHT) == 0) {
			return;
		}
		BlockState over = level.getBlockState(above);
		if (over.isAir() && biome.shouldSnow(level, above)) {
			level.setBlockAndUpdate(above, Blocks.SNOW.defaultBlockState());
		} else if (over.is(BURIED_BY_SNOW) && level.getBrightness(LightLayer.BLOCK, above) < 10
				&& Blocks.SNOW.defaultBlockState().canSurvive(level, above)) {
			boolean tall = over.getBlock() instanceof DoublePlantBlock;
			if (tall) {
				level.setBlock(above.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
			BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, tall ? 3 : 2);
			Block.pushEntitiesUp(over, snow, level, above);
			level.setBlockAndUpdate(above, snow);
			LevelChunk chunk = level.getChunkAt(above);
			chunk.getAttachedOrCreate(PrimordialData.BURIED_PLANTS, Long2ObjectOpenHashMap::new).put(above.asLong(), over);
			chunk.markUnsaved();
		}
	}

	/** One column where it's too warm for snow, given the first free block above its surface: its snow or surface ice melts. */
	public static void thaw(ServerLevel level, BlockPos above) {
		BlockPos surface = above.below();
		BlockState over = level.getBlockState(above);
		if (over.is(Blocks.SNOW) && !placedByPlayer(level, above)) {
			level.removeBlock(above, false);
			LevelChunk chunk = level.getChunkAt(above);
			Long2ObjectOpenHashMap<BlockState> buried = chunk.getAttached(PrimordialData.BURIED_PLANTS);
			BlockState plant = buried == null ? null : buried.remove(above.asLong());
			if (plant == null) {
				return;
			}
			chunk.markUnsaved();
			// a single layer is new snow: someone dug out the snow that buried the plant, and the plant with it
			if (over.getValue(SnowLayerBlock.LAYERS) == 1 || !plant.canSurvive(level, above)) {
				return;
			}
			if (!(plant.getBlock() instanceof DoublePlantBlock)) {
				level.setBlockAndUpdate(above, plant);
			} else if (level.getBlockState(above.above()).isAir()) {
				DoublePlantBlock.placeAt(level, plant, above, Block.UPDATE_CLIENTS);
			}
		} else if (level.getBlockState(surface).is(Blocks.ICE) && !placedByPlayer(level, surface)) {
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
