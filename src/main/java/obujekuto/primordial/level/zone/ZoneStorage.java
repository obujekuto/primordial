package obujekuto.primordial.level.zone;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;

/**
 * The zone cache of one dimension, in region files of 32x32 chunks under {@code data/primordial/zones/}.
 * Each file holds the zone id of each of its chunks and the zones whose first chunk lies in it.
 * Written only by the zone worker thread; read from any thread.
 */
public final class ZoneStorage implements ZoneBuilder.Store {
	private static final Codec<Zone> ZONE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("id").forGetter(Zone::id),
			Codec.STRING.fieldOf("biome").forGetter(Zone::biome),
			Codec.INT.fieldOf("min").forGetter(Zone::minLevel),
			Codec.INT.fieldOf("max").forGetter(Zone::maxLevel),
			Codec.INT.fieldOf("size").forGetter(Zone::size)
	).apply(instance, Zone::new));

	private final Path dir;
	private final Map<Long, Region> regions = new ConcurrentHashMap<>();

	private static final class Region {
		final long[] index = new long[1024];
		final Map<Long, Zone> zones = new ConcurrentHashMap<>();
		volatile boolean dirty;

		Region() {
			Arrays.fill(index, ZoneBuilder.NONE);
		}
	}

	public ZoneStorage(Path dir) {
		this.dir = dir;
	}

	@Override
	public long zoneOf(long chunk) {
		return region(chunk).index[slot(chunk)];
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

	/** Writes every changed region. */
	public void flush() throws IOException {
		Files.createDirectories(dir);
		for (var entry : regions.entrySet()) {
			Region region = entry.getValue();
			if (!region.dirty) {
				continue;
			}
			region.dirty = false;
			CompoundTag tag = new CompoundTag();
			tag.putLongArray("index", region.index.clone());
			tag.store("zones", ZONE_CODEC.listOf(), NbtOps.INSTANCE, List.copyOf(region.zones.values()));
			NbtIo.writeCompressed(tag, file(entry.getKey()));
		}
	}

	private Region region(long chunk) {
		long key = ZoneBuilder.pack(ZoneBuilder.x(chunk) >> 5, ZoneBuilder.z(chunk) >> 5);
		return regions.computeIfAbsent(key, this::load);
	}

	private Region load(long key) {
		Region region = new Region();
		Path file = file(key);
		if (!Files.exists(file)) {
			return region;
		}
		try {
			CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
			tag.getLongArray("index").filter(index -> index.length == 1024)
					.ifPresent(index -> System.arraycopy(index, 0, region.index, 0, 1024));
			tag.read("zones", ZONE_CODEC.listOf(), NbtOps.INSTANCE).orElse(List.of())
					.forEach(zone -> region.zones.put(zone.id(), zone));
		} catch (IOException e) {
			throw new UncheckedIOException("Can't read zone cache " + file + "; delete it to rebuild", e);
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
