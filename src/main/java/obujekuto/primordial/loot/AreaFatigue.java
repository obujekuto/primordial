package obujekuto.primordial.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import obujekuto.primordial.Primordial;

/**
 * Recent counted kills in one dimension, for area fatigue: kills within {@code radius} blocks over the last
 * {@code window} ticks, shared by every player. Kills are kept in square cells one radius wide, so a count only
 * looks at the 3×3 cells around the position. Saved with the dimension, so a restart forgives nothing.
 */
public final class AreaFatigue extends SavedData {
	private record Kill(double x, double z, long time) {
		static final Codec<Kill> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.DOUBLE.fieldOf("x").forGetter(Kill::x),
				Codec.DOUBLE.fieldOf("z").forGetter(Kill::z),
				Codec.LONG.fieldOf("time").forGetter(Kill::time)
		).apply(instance, Kill::new));
	}

	private static final Codec<AreaFatigue> CODEC = Kill.CODEC.listOf().optionalFieldOf("kills", List.of())
			.xmap(AreaFatigue::new, AreaFatigue::kills).codec();
	// datafixers only touch the fields they know; this file has none of command storage's
	public static final SavedDataType<AreaFatigue> TYPE = new SavedDataType<>(Primordial.id("area_fatigue"), AreaFatigue::new, CODEC,
			DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	/** Loaded kills waiting to be sorted into cells, which needs the radius. */
	private List<Kill> unsorted;
	private final Long2ObjectOpenHashMap<Deque<Kill>> cells = new Long2ObjectOpenHashMap<>();
	private int cellRadius;

	public AreaFatigue() {
		this(List.of());
	}

	private AreaFatigue(List<Kill> kills) {
		unsorted = new ArrayList<>(kills);
	}

	private List<Kill> kills() {
		List<Kill> kills = new ArrayList<>(unsorted);
		cells.values().forEach(kills::addAll);
		return kills;
	}

	/** Counts a kill, and forgets the cells whose last one is out of the window. */
	public void add(double x, double z, long time, int radius, long window) {
		sort(radius);
		cells.values().removeIf(kills -> time - kills.peekLast().time() >= window);
		cells.computeIfAbsent(cell(x, z, radius), c -> new ArrayDeque<>()).addLast(new Kill(x, z, time));
		setDirty();
	}

	/** Kills within the radius in the window, counting no further than {@code limit}; drops expired ones from the cells it looks at. */
	public int count(double x, double z, long time, int radius, long window, int limit) {
		sort(radius);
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
					setDirty();
				}
				if (kills.isEmpty()) {
					cells.remove(key);
					continue;
				}
				for (Kill kill : kills) {
					double ox = kill.x() - x;
					double oz = kill.z() - z;
					if (ox * ox + oz * oz <= (double) radius * radius && ++count >= limit) {
						return count;
					}
				}
			}
		}
		return count;
	}

	/** Puts loaded kills, or every kill after the radius changed, into cells of the current radius. */
	private void sort(int radius) {
		if (radius == cellRadius && unsorted.isEmpty()) {
			return;
		}
		List<Kill> all = kills();
		all.sort(Comparator.comparingLong(Kill::time));
		cells.clear();
		unsorted = new ArrayList<>();
		cellRadius = radius;
		for (Kill kill : all) {
			cells.computeIfAbsent(cell(kill.x(), kill.z(), radius), c -> new ArrayDeque<>()).addLast(kill);
		}
	}

	/** Drop and kill XP multiplier: {@code 1 − per kill × recent kills}, never below 0. */
	public static double multiplier(int kills, double perKill) {
		return Math.max(0, 1 - perKill * kills);
	}

	/** The kill count at which the multiplier reaches 0; counting further changes nothing. */
	public static int zeroAt(double perKill) {
		return perKill <= 0 ? Integer.MAX_VALUE : (int) Math.ceil(1 / perKill - 1e-9);
	}

	private static long cell(double x, double z, int radius) {
		return pack((int) Math.floor(x / radius), (int) Math.floor(z / radius));
	}

	private static long pack(int x, int z) {
		return (long) x << 32 | (z & 0xFFFFFFFFL);
	}
}
