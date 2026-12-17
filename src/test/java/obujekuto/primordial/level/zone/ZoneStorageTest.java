package obujekuto.primordial.level.zone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZoneStorageTest {
	static final long CHUNK = ZoneBuilder.pack(3, 4);
	static final Zone ZONE = new Zone(CHUNK, "minecraft:plains", 1, 4, 20);

	@TempDir
	Path dir;

	ZoneStorage saved(int stamp) throws IOException {
		ZoneStorage storage = new ZoneStorage(dir, stamp);
		storage.put(CHUNK, CHUNK);
		storage.putZone(ZONE);
		storage.flush();
		return storage;
	}

	@Test
	void zonesComeBackWithTheSameStamp() throws IOException {
		saved(7);
		ZoneStorage reloaded = new ZoneStorage(dir, 7);
		assertEquals(CHUNK, reloaded.zoneOf(CHUNK));
		assertEquals(ZONE, reloaded.zone(CHUNK));
		try (var files = Files.list(dir)) {
			assertEquals(1, files.count(), "no temporary file is left behind");
		}
	}

	@Test
	void anotherStampRebuilds() throws IOException {
		saved(7);
		assertEquals(ZoneBuilder.NONE, new ZoneStorage(dir, 8).zoneOf(CHUNK));
	}

	@Test
	void aCorruptFileRebuilds() throws IOException {
		saved(7);
		try (var files = Files.list(dir)) {
			Files.writeString(files.findFirst().orElseThrow(), "not a region");
		}
		assertEquals(ZoneBuilder.NONE, new ZoneStorage(dir, 7).zoneOf(CHUNK));
	}

	@Test
	void unloadedRegionsAreNotReadOnLookup() throws IOException {
		saved(7);
		ZoneStorage reloaded = new ZoneStorage(dir, 7);
		assertNull(reloaded.loadedZoneAt(CHUNK));
		reloaded.zone(reloaded.zoneOf(CHUNK));
		assertEquals(ZONE, reloaded.loadedZoneAt(CHUNK));
	}

	@Test
	void clearForgetsEverything() throws IOException {
		ZoneStorage storage = saved(7);
		storage.clear();
		assertEquals(ZoneBuilder.NONE, storage.zoneOf(CHUNK));
		assertEquals(ZoneBuilder.NONE, new ZoneStorage(dir, 7).zoneOf(CHUNK));
	}
}
