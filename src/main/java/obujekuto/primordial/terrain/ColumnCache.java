package obujekuto.primordial.terrain;

/**
 * Remembers one number per column, as biomes, structures and water levels ask for the same spots over and over.
 * Threads may overwrite each other's.
 *
 * @param spacing blocks between the columns that are usually asked for
 */
record ColumnCache(int spacing, Known[] known) {
	private record Known(int blockX, int blockZ, float value) {
	}

	interface Source {
		float at(int blockX, int blockZ);
	}

	ColumnCache(int spacing) {
		this(spacing, new Known[1 << 16]);
	}

	float get(int blockX, int blockZ, Source source) {
		Known found = known[slot(blockX, blockZ)];
		if (found == null || found.blockX != blockX || found.blockZ != blockZ) {
			float value = source.at(blockX, blockZ);
			put(blockX, blockZ, value);
			return value;
		}
		return found.value;
	}

	void put(int blockX, int blockZ, float value) {
		known[slot(blockX, blockZ)] = new Known(blockX, blockZ, value);
	}

	private int slot(int blockX, int blockZ) {
		return Math.floorDiv(blockX, spacing) & 255 | (Math.floorDiv(blockZ, spacing) & 255) << 8;
	}
}
