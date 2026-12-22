package obujekuto.primordial.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.core.data.Settling;

/**
 * How dangerous a place is, from 0 (fully settled) to 1 (wild): the inverse of vanilla's regional difficulty. The more
 * time players have spent in a chunk (its inhabited time), the safer it is, and time without them brings the danger
 * back. The spawn area is always safe, and the Nether and End never get safer than their floor.
 */
public final class Danger {
	private static final double TICKS_PER_HOUR = 72_000;
	/** A chunk's settling is recorded each time players have spent this many more ticks there. */
	private static final int RECORD_TICKS = 12_000;

	private Danger() {
	}

	public static double at(ServerLevel level, BlockPos pos) {
		DangerConfig config = PrimordialConfig.get().danger();
		if (inSpawnArea(level, pos)) {
			return 0;
		}
		double settled = settledHours(level, level.getChunkAt(pos)) / config.settleHours();
		double floor = level.dimension() == Level.NETHER ? config.netherDangerFloor() : level.dimension() == Level.END ? config.endDangerFloor() : 0;
		return Math.max(floor, Math.pow(1 - settled, config.settleCurve()));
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
