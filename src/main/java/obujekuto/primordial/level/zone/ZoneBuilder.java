package obujekuto.primordial.level.zone;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Comparator;

/**
 * Works out zones from a biome map sampled once per chunk (coredoc section 5). Pure logic: the biome map,
 * level curve and storage are passed in, so it runs the same on fake grids in tests.
 *
 * <p>The result never depends on which chunk is asked about first:
 * <ul>
 * <li>A <b>piece</b> is a connected patch of one biome. A patch bigger than {@code maxChunks} is cut by a fixed
 * grid of cells into the connected parts inside each cell.</li>
 * <li>A piece of at least {@code minChunks} non-edge chunks is <b>real</b>: it becomes one zone per distance band.</li>
 * <li>A smaller piece joins the largest real zone touching it. Edge chunks (rivers, beaches), and small pieces
 * touching no real zone, join the largest real zone among the nearest ones. With none within
 * {@link #EDGE_SEARCH_RADIUS} chunks, they form a zone of their own.</li>
 * </ul>
 * Not thread-safe: one builder per dimension, used by one thread.
 */
public final class ZoneBuilder {
	public record Biome(String id, boolean edge, int levelBonus) {
	}

	public interface Sampler {
		Biome sample(int chunkX, int chunkZ);
	}

	public interface Curve {
		int level(int chunkX, int chunkZ);
	}

	public interface Store {
		/** Zone id of the chunk, or {@link #NONE} when not worked out yet. */
		long zoneOf(long chunk);

		void put(long chunk, long zoneId);

		Zone zone(long id);

		void putZone(Zone zone);
	}

	public record Settings(int minWidth, int maxWidth, int minChunks, int maxChunks, int maxLevel) {
	}

	/** No zone. Not a valid chunk position: no world reaches chunk z = -2^31. */
	public static final long NONE = Long.MIN_VALUE;
	/** Bump when a change here makes zones come out differently, so cached zones are rebuilt. */
	public static final int VERSION = 1;
	/** How far edge chunks look for a real zone before becoming a zone themselves. */
	static final int EDGE_SEARCH_RADIUS = 16;
	private static final int MEMO_LIMIT = 500_000;
	private static final int[][] NEIGHBOURS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

	private final Sampler sampler;
	private final Curve curve;
	private final Store store;
	private final Settings settings;
	private final int cellSize;
	private final Long2ObjectOpenHashMap<Biome> samples = new Long2ObjectOpenHashMap<>();
	private final Long2ObjectOpenHashMap<LongList> pieces = new Long2ObjectOpenHashMap<>();
	private final LongSet hugePatches = new LongOpenHashSet();

	public ZoneBuilder(Sampler sampler, Curve curve, Store store, Settings settings) {
		this.sampler = sampler;
		this.curve = curve;
		this.store = store;
		this.settings = settings;
		this.cellSize = Math.max(1, (int) Math.sqrt(settings.maxChunks()));
	}

	public static long pack(int x, int z) {
		return (x & 0xFFFFFFFFL) | ((long) z << 32);
	}

	public static int x(long chunk) {
		return (int) chunk;
	}

	public static int z(long chunk) {
		return (int) (chunk >> 32);
	}

	/** The zone of the chunk, working it out (and everything it depends on) if needed. */
	public long zoneOf(int x, int z) {
		long chunk = pack(x, z);
		long known = store.zoneOf(chunk);
		if (known != NONE) {
			return known;
		}
		if (samples.size() > MEMO_LIMIT) {
			samples.clear();
			pieces.clear();
			hugePatches.clear();
		}
		if (!sample(chunk).edge()) {
			LongList piece = piece(chunk);
			if (piece.size() >= settings.minChunks()) {
				return buildZones(piece, chunk);
			}
			long joined = largestTouchingZone(piece);
			if (joined != NONE) {
				piece.forEach(c -> store.put(c, joined));
				return joined;
			}
		}
		long nearest = nearestRealZone(chunk);
		if (nearest != NONE) {
			store.put(chunk, nearest);
			return nearest;
		}
		// No real zone nearby: the chunks of this piece that are just as far from one become a zone of their own.
		LongList isolated = new LongArrayList();
		for (long member : piece(chunk)) {
			long memberNearest = nearestRealZone(member);
			if (memberNearest == NONE) {
				isolated.add(member);
			} else {
				store.put(member, memberNearest);
			}
		}
		return buildZones(isolated, chunk);
	}

	/** Zone of the chunk if it's part of a real piece, else NONE. */
	private long realZoneOf(long chunk) {
		if (sample(chunk).edge()) {
			return NONE;
		}
		LongList piece = piece(chunk);
		if (piece.size() < settings.minChunks()) {
			return NONE;
		}
		long known = store.zoneOf(chunk);
		return known != NONE ? known : buildZones(piece, chunk);
	}

	private long largestTouchingZone(LongList piece) {
		LongSet inPiece = new LongOpenHashSet(piece);
		long best = NONE;
		for (int i = 0; i < piece.size(); i++) {
			long chunk = piece.getLong(i);
			for (int[] d : NEIGHBOURS) {
				long neighbour = pack(x(chunk) + d[0], z(chunk) + d[1]);
				if (!inPiece.contains(neighbour)) {
					best = larger(best, realZoneOf(neighbour));
				}
			}
		}
		return best;
	}

	/** Largest real zone at the smallest ring distance (Manhattan) from the chunk, or NONE if none is close. */
	private long nearestRealZone(long chunk) {
		int cx = x(chunk);
		int cz = z(chunk);
		for (int d = 1; d <= EDGE_SEARCH_RADIUS; d++) {
			long best = NONE;
			for (int i = 0; i < d; i++) {
				best = larger(best, realZoneOf(pack(cx + i, cz + d - i)));
				best = larger(best, realZoneOf(pack(cx + d - i, cz - i)));
				best = larger(best, realZoneOf(pack(cx - i, cz - d + i)));
				best = larger(best, realZoneOf(pack(cx - d + i, cz + i)));
			}
			if (best != NONE) {
				return best;
			}
		}
		return NONE;
	}

	/** The bigger zone, ties broken by the lower id. */
	private long larger(long a, long b) {
		if (a == NONE || b == NONE) {
			return a == NONE ? b : a;
		}
		int sizeA = store.zone(a).size();
		int sizeB = store.zone(b).size();
		if (sizeA != sizeB) {
			return sizeA > sizeB ? a : b;
		}
		return Math.min(a, b);
	}

	/** Splits a piece into distance bands of at most maxWidth levels and stores one zone per band. */
	private long buildZones(LongList piece, long asked) {
		Biome biome = sample(piece.getLong(0));
		int[] levels = new int[piece.size()];
		int low = Integer.MAX_VALUE;
		for (int i = 0; i < piece.size(); i++) {
			long chunk = piece.getLong(i);
			levels[i] = curve.level(x(chunk), z(chunk));
			low = Math.min(low, levels[i]);
		}
		Long2ObjectOpenHashMap<LongList> bands = new Long2ObjectOpenHashMap<>();
		for (int i = 0; i < piece.size(); i++) {
			bands.computeIfAbsent((levels[i] - low) / settings.maxWidth(), b -> new LongArrayList()).add(piece.getLong(i));
		}
		for (LongList band : bands.values()) {
			long id = band.longStream().boxed().min(Comparator.comparingInt(ZoneBuilder::x).thenComparingInt(ZoneBuilder::z)).orElseThrow();
			int min = Integer.MAX_VALUE;
			int max = Integer.MIN_VALUE;
			for (int i = 0; i < band.size(); i++) {
				int level = Math.min(settings.maxLevel(), curve.level(x(band.getLong(i)), z(band.getLong(i))) + biome.levelBonus());
				min = Math.min(min, level);
				max = Math.max(max, level);
			}
			int[] range = range(min, max, settings);
			store.putZone(new Zone(id, biome.id(), range[0], range[1], band.size()));
			band.forEach(c -> store.put(c, id));
		}
		return store.zoneOf(asked);
	}

	/** Widens a range narrower than minWidth around its middle, keeping it within 1..maxLevel. */
	static int[] range(int min, int max, Settings settings) {
		if (max - min + 1 >= settings.minWidth()) {
			return new int[]{min, max};
		}
		int low = Math.max(1, Math.round((min + max) / 2f) - settings.minWidth() / 2);
		int high = low + settings.minWidth() - 1;
		if (high > settings.maxLevel()) {
			high = settings.maxLevel();
			low = Math.max(1, high - settings.minWidth() + 1);
		}
		return new int[]{low, high};
	}

	/** The connected same-biome patch holding the chunk, or its part within the chunk's grid cell if the patch is huge. */
	private LongList piece(long chunk) {
		LongList cached = pieces.get(chunk);
		if (cached != null) {
			return cached;
		}
		String biome = sample(chunk).id();
		LongList piece;
		if (hugePatches.contains(chunk)) {
			piece = fill(chunk, biome, true, Integer.MAX_VALUE);
		} else {
			piece = fill(chunk, biome, false, settings.maxChunks() + 1);
			if (piece.size() > settings.maxChunks()) {
				piece.forEach(hugePatches::add);
				piece = fill(chunk, biome, true, Integer.MAX_VALUE);
			}
		}
		for (int i = 0; i < piece.size(); i++) {
			pieces.put(piece.getLong(i), piece);
		}
		return piece;
	}

	private LongList fill(long start, String biome, boolean inCell, int limit) {
		int cellX = Math.floorDiv(x(start), cellSize);
		int cellZ = Math.floorDiv(z(start), cellSize);
		LongList found = new LongArrayList();
		LongSet seen = new LongOpenHashSet();
		LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
		queue.enqueue(start);
		seen.add(start);
		while (!queue.isEmpty() && found.size() < limit) {
			long chunk = queue.dequeueLong();
			found.add(chunk);
			for (int[] d : NEIGHBOURS) {
				int nx = x(chunk) + d[0];
				int nz = z(chunk) + d[1];
				long neighbour = pack(nx, nz);
				if (inCell && (Math.floorDiv(nx, cellSize) != cellX || Math.floorDiv(nz, cellSize) != cellZ)) {
					continue;
				}
				if (seen.add(neighbour) && sample(neighbour).id().equals(biome)) {
					queue.enqueue(neighbour);
				}
			}
		}
		return found;
	}

	private Biome sample(long chunk) {
		Biome biome = samples.get(chunk);
		if (biome == null) {
			biome = sampler.sample(x(chunk), z(chunk));
			samples.put(chunk, biome);
		}
		return biome;
	}
}
