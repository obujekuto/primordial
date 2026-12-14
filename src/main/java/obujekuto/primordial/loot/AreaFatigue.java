package obujekuto.primordial.loot;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Recent mob deaths in one dimension, for area fatigue: kills within {@code radius} blocks over the last
 * {@code window} ticks, shared by every player. Kills are kept in square cells one radius wide, so a count only
 * looks at the 3×3 cells around the position. Kept in memory: a restart forgives everything.
 */
public final class AreaFatigue {
	private record Kill(double x, double z, long time) {
	}

	private final Long2ObjectOpenHashMap<Deque<Kill>> cells = new Long2ObjectOpenHashMap<>();

	public void add(double x, double z, long time, int radius) {
		cells.computeIfAbsent(cell(x, z, radius), c -> new ArrayDeque<>()).addLast(new Kill(x, z, time));
	}

	/** Kills within the radius in the window; drops expired ones from the cells it looks at. */
	public int count(double x, double z, long time, int radius, long window) {
		int cellX = (int) Math.floor(x / radius);
		int cellZ = (int) Math.floor(z / radius);
		int count = 0;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				long key = pack(cellX + dx, cellZ + dz);
				Deque<Kill> kills = cells.get(key);
				if (kills == null) {
					continue;
				}
				while (!kills.isEmpty() && time - kills.peekFirst().time() >= window) {
					kills.removeFirst();
				}
				if (kills.isEmpty()) {
					cells.remove(key);
					continue;
				}
				for (Kill kill : kills) {
					double ox = kill.x() - x;
					double oz = kill.z() - z;
					if (ox * ox + oz * oz <= (double) radius * radius) {
						count++;
					}
				}
			}
		}
		return count;
	}

	/** Drop and kill XP multiplier: {@code 1 − per kill × recent kills}, never below 0. */
	public static double multiplier(int kills, double perKill) {
		return Math.max(0, 1 - perKill * kills);
	}

	private static long cell(double x, double z, int radius) {
		return pack((int) Math.floor(x / radius), (int) Math.floor(z / radius));
	}

	private static long pack(int x, int z) {
		return (long) x << 32 | (z & 0xFFFFFFFFL);
	}
}
