package obujekuto.primordial.level.zone;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import obujekuto.primordial.level.zone.ZoneBuilder.Biome;
import obujekuto.primordial.level.zone.ZoneBuilder.Settings;
import org.junit.jupiter.api.Test;

class ZoneBuilderTest {
	static final Settings SETTINGS = new Settings(3, 8, 16, 2048, 80);
	static final Set<String> EDGES = Set.of("river", "beach");

	/** Every chunk has the same level unless a test needs distance. */
	static final ZoneBuilder.Curve FLAT = (x, z) -> 20;
	/** One level per chunk eastward: a 30-chunk-wide patch spans 30 levels. */
	static final ZoneBuilder.Curve EASTWARD = (x, z) -> Math.clamp(1 + x, 1, 80);

	static final class MemoryStore implements ZoneBuilder.Store {
		final Map<Long, Long> chunks = new HashMap<>();
		final Map<Long, Zone> zones = new HashMap<>();

		@Override
		public long zoneOf(long chunk) {
			return chunks.getOrDefault(chunk, ZoneBuilder.NONE);
		}

		@Override
		public void put(long chunk, long zoneId) {
			chunks.put(chunk, zoneId);
		}

		@Override
		public Zone zone(long id) {
			return zones.get(id);
		}

		@Override
		public void putZone(Zone zone) {
			zones.put(zone.id(), zone);
		}

		Zone at(int x, int z) {
			return zones.get(chunks.get(ZoneBuilder.pack(x, z)));
		}
	}

	/** A map drawn with one letter per chunk; outside it everything is {@code outside}. */
	static ZoneBuilder.Sampler grid(String outside, Map<Character, String> legend, String... rows) {
		return (x, z) -> {
			String id = z >= 0 && z < rows.length && x >= 0 && x < rows[z].length() ? legend.get(rows[z].charAt(x)) : outside;
			return new Biome(id, EDGES.contains(id), 0);
		};
	}

	static ZoneBuilder.Sampler blocks(String outside, Map<Character, String> legend, int scale, String... rows) {
		ZoneBuilder.Sampler small = grid(outside, legend, rows);
		return (x, z) -> small.sample(Math.floorDiv(x, scale), Math.floorDiv(z, scale));
	}

	@Test
	void twoBiomesMakeTwoZones() {
		MemoryStore store = new MemoryStore();
		ZoneBuilder builder = new ZoneBuilder(blocks("plains", Map.of('F', "forest", 'P', "plains"), 5, "FP"), FLAT, store, SETTINGS);

		Zone forest = store.zones.get(builder.zoneOf(2, 2));
		Zone plains = store.zones.get(builder.zoneOf(7, 2));

		assertEquals("forest", forest.biome());
		assertEquals(25, forest.size());
		assertEquals("plains", plains.biome());
		assertEquals(ZoneBuilder.pack(0, 0), forest.id(), "id is the first chunk");
	}

	@Test
	void riverChunksJoinTheBanks() {
		MemoryStore store = new MemoryStore();
		var legend = Map.of('F', "forest", 'R', "river", 'D', "desert");
		String row = "FFFFFRDDDDD";
		ZoneBuilder builder = new ZoneBuilder(grid("ocean", legend, row, row, row, row, row, row, row, row), FLAT, store, SETTINGS);

		for (int z = 1; z < 7; z++) {
			String biome = store.zones.get(builder.zoneOf(5, z)).biome();
			assertTrue(biome.equals("forest") || biome.equals("desert"), "river chunk joined " + biome);
		}
		assertTrue(store.zones.values().stream().noneMatch(zone -> zone.biome().equals("river")));
	}

	@Test
	void smallPatchJoinsLargestNeighbour() {
		MemoryStore store = new MemoryStore();
		var legend = Map.of('P', "plains", 'S', "swamp", 'F', "forest");
		ZoneBuilder builder = new ZoneBuilder(blocks("plains", legend, 3,
				"PPPP",
				"PSPP",
				"FFFF"), FLAT, store, SETTINGS);

		Zone joined = store.zones.get(builder.zoneOf(4, 4));
		assertEquals("plains", joined.biome(), "3x3 swamp joins the bigger plains, not " + joined + " zones " + store.zones.values());
	}

	@Test
	void hugeOceanIsCutIntoBoundedZones() {
		MemoryStore store = new MemoryStore();
		ZoneBuilder builder = new ZoneBuilder((x, z) -> new Biome("ocean", false, 0), FLAT, store, SETTINGS);

		Zone a = store.zones.get(builder.zoneOf(0, 0));
		Zone b = store.zones.get(builder.zoneOf(200, 0));

		assertNotEquals(a.id(), b.id());
		assertEquals(45 * 45, a.size(), "one grid cell of 45x45 chunks");
		assertTrue(a.size() <= SETTINGS.maxChunks());
	}

	@Test
	void rareBiomesAreHigherLevel() {
		MemoryStore store = new MemoryStore();
		ZoneBuilder common = new ZoneBuilder((x, z) -> new Biome("plains", false, 0), FLAT, store, SETTINGS);
		MemoryStore rareStore = new MemoryStore();
		ZoneBuilder rare = new ZoneBuilder((x, z) -> new Biome("pale_garden", false, 6), FLAT, rareStore, SETTINGS);
		Zone plains = store.zones.get(common.zoneOf(0, 0));
		Zone garden = rareStore.zones.get(rare.zoneOf(0, 0));
		assertEquals(plains.minLevel() + 6, garden.minLevel());
		assertEquals(plains.maxLevel() + 6, garden.maxLevel());
	}

	@Test
	void widePatchesSplitIntoDistanceBands() {
		MemoryStore store = new MemoryStore();
		ZoneBuilder builder = new ZoneBuilder(blocks("ocean", Map.of('F', "forest"), 1, "F".repeat(30), "F".repeat(30)), EASTWARD, store, SETTINGS);

		for (int x = 0; x < 30; x++) {
			builder.zoneOf(x, 0);
		}
		List<Zone> forests = store.zones.values().stream().filter(zone -> zone.biome().equals("forest")).toList();
		assertEquals(4, forests.size(), "levels 1-30 in bands of 8");
		for (Zone zone : forests) {
			assertTrue(zone.maxLevel() - zone.minLevel() + 1 <= 8, zone.toString());
		}
		assertEquals(1, store.at(0, 0).minLevel());
		assertEquals(8, store.at(7, 1).maxLevel());
		assertEquals(9, store.at(8, 1).minLevel());
	}

	@Test
	void narrowRangesWidenAroundTheirMiddle() {
		assertArrayEquals(new int[]{23, 25}, ZoneBuilder.range(24, 24, SETTINGS));
		assertArrayEquals(new int[]{24, 27}, ZoneBuilder.range(24, 27, SETTINGS));
		assertArrayEquals(new int[]{1, 3}, ZoneBuilder.range(1, 1, SETTINGS));
		assertArrayEquals(new int[]{78, 80}, ZoneBuilder.range(80, 80, SETTINGS));
	}

	@Test
	void resultDoesNotDependOnTheOrderChunksAreAskedFor() {
		ZoneBuilder.Sampler noise = noiseMap(42);
		List<long[]> chunks = new ArrayList<>();
		for (int x = -40; x < 40; x++) {
			for (int z = -40; z < 40; z++) {
				chunks.add(new long[]{x, z});
			}
		}
		MemoryStore first = build(noise, chunks);
		Collections.shuffle(chunks, new Random(7));
		MemoryStore second = build(noise, chunks);
		Collections.reverse(chunks);
		MemoryStore third = build(noise, chunks);

		for (long[] c : chunks) {
			long key = ZoneBuilder.pack((int) c[0], (int) c[1]);
			assertEquals(first.zone(first.zoneOf(key)), second.zone(second.zoneOf(key)), "chunk " + c[0] + "," + c[1]);
			assertEquals(first.zone(first.zoneOf(key)), third.zone(third.zoneOf(key)), "chunk " + c[0] + "," + c[1]);
		}
	}

	@Test
	void buildingA32By32AreaIsFast() {
		ZoneBuilder.Sampler noise = noiseMap(3);
		ZoneBuilder builder = new ZoneBuilder(noise, (x, z) -> 1 + Math.abs(x) / 16, new MemoryStore(), SETTINGS);
		long start = System.nanoTime();
		for (int x = 0; x < 32; x++) {
			for (int z = 0; z < 32; z++) {
				builder.zoneOf(x, z);
			}
		}
		double msPerChunk = (System.nanoTime() - start) / 1e6 / 1024;
		assertTrue(msPerChunk < 2, msPerChunk + " ms per chunk, not counting biome sampling");
	}

	private static MemoryStore build(ZoneBuilder.Sampler sampler, List<long[]> order) {
		MemoryStore store = new MemoryStore();
		ZoneBuilder builder = new ZoneBuilder(sampler, (x, z) -> 1 + Math.abs(x + z) / 6, store, SETTINGS);
		for (long[] c : order) {
			builder.zoneOf((int) c[0], (int) c[1]);
		}
		return store;
	}

	/** Blobby biome patches of mixed sizes with rivers along some borders. */
	private static ZoneBuilder.Sampler noiseMap(long seed) {
		String[] biomes = {"forest", "plains", "desert", "taiga", "swamp"};
		return (x, z) -> {
			double v = smooth(seed, x / 9.0, z / 9.0) + 0.35 * smooth(seed + 1, x / 3.0, z / 3.0);
			if (Math.abs(smooth(seed + 2, x / 14.0, z / 14.0)) < 0.04) {
				return new Biome("river", true, 0);
			}
			int index = Math.floorMod((int) Math.floor(v * 4), biomes.length);
			return new Biome(biomes[index], false, 0);
		};
	}

	private static double smooth(long seed, double x, double z) {
		int x0 = (int) Math.floor(x);
		int z0 = (int) Math.floor(z);
		double fx = x - x0;
		double fz = z - z0;
		double a = corner(seed, x0, z0);
		double b = corner(seed, x0 + 1, z0);
		double c = corner(seed, x0, z0 + 1);
		double d = corner(seed, x0 + 1, z0 + 1);
		double top = a + (b - a) * fx;
		double bottom = c + (d - c) * fx;
		return top + (bottom - top) * fz;
	}

	private static double corner(long seed, int x, int z) {
		return new Random(seed * 31 + x * 73856093L ^ z * 19349663L).nextDouble() * 2 - 1;
	}
}
