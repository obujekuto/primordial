package obujekuto.primordial.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * How dangerous a place is, from 0 (fully settled) to 1 (wild): the inverse of vanilla's regional difficulty. The more
 * time players have spent in a chunk (its inhabited time), the safer it is; the spawn area is always safe, and the
 * Nether and End never get safer than their floor.
 */
public final class Danger {
	private Danger() {
	}

	public static double at(ServerLevel level, BlockPos pos) {
		DangerConfig config = PrimordialConfig.get().danger();
		if (inSpawnArea(level, pos)) {
			return 0;
		}
		double hours = level.getChunkAt(pos).getInhabitedTime() / 72_000.0;
		double settled = Math.min(1, hours / config.settleHours());
		double floor = level.dimension() == Level.NETHER ? config.netherDangerFloor() : level.dimension() == Level.END ? config.endDangerFloor() : 0;
		return Math.max(floor, Math.pow(1 - settled, config.settleCurve()));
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
