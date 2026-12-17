package obujekuto.primordial.level.zone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import obujekuto.primordial.Primordial;

/**
 * The zone cache of one dimension, in region files of 32x32 chunks under {@code data/primordial/zones/}.
 * Each file holds the zone id of each of its chunks, the zones whose first chunk lies in it, and the stamp of the
 * settings it was built with: a file with another stamp, or one that can't be read, is thrown away and rebuilt.
 * Written only by the zone worker thread; read from any thread. Regions unused for a while are dropped from memory.
 */
public final class ZoneStorage implements ZoneBuilder.Store {
	private static final Codec<Zone> ZONE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("id").forGetter(Zone::id),
			Codec.STRING.fieldOf("biome").forGetter(Zone::biome),
			Codec.INT.fieldOf("min").forGetter(Zone::minLevel),
			Codec.INT.fieldOf("max").forGetter(Zone::maxLevel),
			Codec.INT.fieldOf("size").forGetter(Zone::size)
	).apply(instance, Zone::new));

	private static final long IDLE_NANOS = TimeUnit.MINUTES.toNanos(5);

	private final Path dir;
	private final int stamp;
	private final Map<Long, Region> regions = new ConcurrentHashMap<>();

	private static final class Region {
		final long[] index = new long[1024];
		final Map<Long, Zone> zones = new ConcurrentHashMap<>();
		volatile boolean dirty;
		volatile long used = System.nanoTime();

		Region() {
			Arrays.fill(index, ZoneBuilder.NONE);
		}
	}

	public ZoneStorage(Path dir, int stamp) {
		this.dir = dir;
		this.stamp = stamp;
	}

	@Override
	public long zoneOf(long chunk) {
		return region(chunk).index[slot(chunk)];
	}

	/** The chunk's zone if it is worked out and in memory, else null; never reads a file. */
	public Zone loadedZoneAt(long chunk) {
		Region region = regions.get(regionKey(chunk));
		if (region == null || region.index[slot(chunk)] == ZoneBuilder.NONE) {
			return null;
		}
		region.used = System.nanoTime();
		long id = region.index[slot(chunk)];
		Region home = regions.get(regionKey(id));
		if (home == null) {
			return null;
		}
		home.used = System.nanoTime();
		return home.zones.get(id);
	}

	@Override
	public void put(long chunk, long zoneId) {
		Region region = region(chunk);
		region.index[slot(chunk)] = zoneId;
		region.dirty = true;
	}

	@Override
	public Zone zone(long id) {
		return region(id).zones.get(id);
	}

	@Override
	public void putZone(Zone zone) {
		Region region = region(zone.id());
		region.zones.put(zone.id(), zone);
		region.dirty = true;
	}

	/** Writes every changed region, each through a temporary file, and drops regions that have been idle. */
	public void flush() throws IOException {
		Files.createDirectories(dir);
		long now = System.nanoTime();
		for (var it = regions.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			Region region = entry.getValue();
			if (region.dirty) {
				region.dirty = false;
				CompoundTag tag = new CompoundTag();
				tag.putInt("stamp", stamp);
				tag.putLongArray("index", region.index.clone());
				tag.store("zones", ZONE_CODEC.listOf(), NbtOps.INSTANCE, List.copyOf(region.zones.values()));
				Path file = file(entry.getKey());
				Path temp = file.resolveSibling(file.getFileName() + ".tmp");
				NbtIo.writeCompressed(tag, temp);
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} else if (now - region.used > IDLE_NANOS) {
				it.remove();
			}
		}
	}

	/** Forgets every zone, on disk too. Call from the zone worker thread. */
	public void clear() throws IOException {
		regions.clear();
		if (Files.isDirectory(dir)) {
			try (var files = Files.list(dir)) {
				for (Path file : (Iterable<Path>) files::iterator) {
					Files.delete(file);
				}
			}
		}
	}

	private Region region(long chunk) {
		Region region = regions.computeIfAbsent(regionKey(chunk), this::load);
		region.used = System.nanoTime();
		return region;
	}

	private static long regionKey(long chunk) {
		return ZoneBuilder.pack(ZoneBuilder.x(chunk) >> 5, ZoneBuilder.z(chunk) >> 5);
	}

	private Region load(long key) {
		Region region = new Region();
		Path file = file(key);
		if (!Files.exists(file)) {
			return region;
		}
		try {
			CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
			if (tag.getIntOr("stamp", 0) != stamp) {
				return region;
			}
			tag.getLongArray("index").filter(index -> index.length == 1024)
					.ifPresent(index -> System.arraycopy(index, 0, region.index, 0, 1024));
			tag.read("zones", ZONE_CODEC.listOf(), NbtOps.INSTANCE).orElse(List.of())
					.forEach(zone -> region.zones.put(zone.id(), zone));
		} catch (IOException e) {
			Primordial.LOGGER.warn("Zone cache {} can't be read and will be rebuilt", file, e);
		}
		return region;
	}

	private Path file(long key) {
		return dir.resolve("r." + ZoneBuilder.x(key) + "." + ZoneBuilder.z(key) + ".dat");
	}

	private static int slot(long chunk) {
		return (ZoneBuilder.x(chunk) & 31) | (ZoneBuilder.z(chunk) & 31) << 5;
	}
}
