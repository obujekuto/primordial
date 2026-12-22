package obujekuto.primordial.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.core.data.Settling;

/**
 * How dangerous a place is, from 0 (safe) to 1 (the far wild). Land gets wilder with the distance from world spawn, and
 * safer the more time players have spent in a chunk (its inhabited time); time without them brings the danger back.
 * The spawn area is always safe, and the Nether and End never get safer than their floor. Vanilla's regional difficulty
 * follows the danger too ({@link #difficulty}).
 */
public final class Danger {
	private static final double TICKS_PER_HOUR = 72_000;
	/** A chunk's settling is recorded each time players have spent this many more ticks there. */
	private static final int RECORD_TICKS = 12_000;
	/** Vanilla's regional difficulty rises with the world's age between these ticks, and with a chunk's inhabited time up to the last. */
	private static final long AGE_START = 72_000;
	private static final long AGE_FULL = 1_512_000;
	private static final long INHABITED_FULL = 3_600_000;

	private Danger() {
	}

	public static double at(ServerLevel level, BlockPos pos) {
		DangerConfig config = PrimordialConfig.get().danger();
		if (inSpawnArea(level, pos)) {
			return 0;
		}
		double settled = settledHours(level, level.getChunkAt(pos)) / config.settleHours();
		double floor = level.dimension() == Level.NETHER ? config.netherDangerFloor() : level.dimension() == Level.END ? config.endDangerFloor() : 0;
		return Math.max(floor, wild(level, pos) * Math.pow(1 - settled, config.settleCurve()));
	}

	/**
	 * The danger of land nobody has lived in: 0 in the spawn area, gradient_start_danger at its edge, rising evenly to 1
	 * over gradient_blocks. A block in the Nether counts as 8, like portals do. The End is wild everywhere. Doesn't
	 * touch the chunk, so world generation can ask too.
	 */
	public static double wild(ServerLevel level, BlockPos pos) {
		if (inSpawnArea(level, pos)) {
			return 0;
		}
		if (level.dimension() == Level.END) {
			return 1;
		}
		DangerConfig config = PrimordialConfig.get().danger();
		BlockPos spawn = level.getRespawnData().pos();
		double scale = level.dimensionType().coordinateScale();
		double distance = Math.hypot(pos.getX() * scale - spawn.getX(), pos.getZ() * scale - spawn.getZ());
		double out = Math.clamp((distance - config.spawnSafeRadiusChunks() * 16) / config.gradientBlocks(), 0, 1);
		return config.gradientStartDanger() + (1 - config.gradientStartDanger()) * out;
	}

	/**
	 * Vanilla's regional difficulty for this danger: danger stands in for both the world's age and the chunk's inhabited
	 * time, and limits what the moon adds. Danger 0 is vanilla's lowest value for the world's difficulty, 1 its highest.
	 */
	public static DifficultyInstance difficulty(ServerLevel level, BlockPos pos, double danger) {
		return new DifficultyInstance(level.getDifficulty(), AGE_START + Math.round(danger * (AGE_FULL - AGE_START)),
				Math.round(danger * INHABITED_FULL), level.getMoonBrightness(pos));
	}

	/**
	 * Hours of settling the chunk has left, at most settle_hours: time with players near adds to it, time without takes
	 * it away, a fully settled chunk's in abandon_hours. Both only count while the server ticks.
	 */
	public static double settledHours(ServerLevel level, LevelChunk chunk) {
		DangerConfig config = PrimordialConfig.get().danger();
		double full = config.settleHours() * TICKS_PER_HOUR;
		Settling last = chunk.getAttachedOrElse(PrimordialData.SETTLING, null);
		if (last == null) {
			return Math.min(full, chunk.getInhabitedTime()) / TICKS_PER_HOUR;
		}
		long lived = chunk.getInhabitedTime() - last.inhabited();
		long empty = Math.max(0, level.getGameTime() - last.time() - lived);
		double left = Math.max(0, last.settled() - empty * config.settleHours() / config.abandonHours());
		return Math.min(full, left + lived) / TICKS_PER_HOUR;
	}

	/** Called every tick for each chunk near a player, after vanilla counts the tick as inhabited. */
	public static void inhabited(ServerLevel level, LevelChunk chunk) {
		if (chunk.getInhabitedTime() % RECORD_TICKS == 0) {
			chunk.setAttached(PrimordialData.SETTLING,
					new Settling(Math.round(settledHours(level, chunk) * TICKS_PER_HOUR), chunk.getInhabitedTime(), level.getGameTime()));
		}
	}

	/** Within spawn_safe_radius_chunks chunks of world spawn, in the spawn dimension. */
	public static boolean inSpawnArea(ServerLevel level, BlockPos pos) {
		LevelData.RespawnData spawn = level.getRespawnData();
		int radius = PrimordialConfig.get().danger().spawnSafeRadiusChunks();
		return spawn.dimension() == level.dimension()
				&& Math.abs((pos.getX() >> 4) - (spawn.pos().getX() >> 4)) <= radius
				&& Math.abs((pos.getZ() >> 4) - (spawn.pos().getZ() >> 4)) <= radius;
	}
}
