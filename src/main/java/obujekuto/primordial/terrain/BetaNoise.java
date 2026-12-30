package obujekuto.primordial.terrain;

import net.minecraft.util.RandomSource;

/** The flat noises of Beta 1.7.3: Perlin for land height and hilliness, simplex for its hidden climate. Seeded alike, they match Beta's. */
final class BetaNoise {
	private static final int[][] CORNERS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {1, 0}, {-1, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 1}, {0, -1}};
	private static final double SKEW = (Math.sqrt(3) - 1) / 2;
	private static final double UNSKEW = (3 - Math.sqrt(3)) / 6;

	private final double offsetX;
	private final double offsetY;
	private final double offsetZ;
	private final int[] shuffled = new int[512];

	private BetaNoise(RandomSource random) {
		offsetX = random.nextDouble() * 256;
		offsetY = random.nextDouble() * 256;
		offsetZ = random.nextDouble() * 256;
		for (int i = 0; i < 256; i++) {
			shuffled[i] = i;
		}
		for (int i = 0; i < 256; i++) {
			int other = i + random.nextInt(256 - i);
			int value = shuffled[other];
			shuffled[other] = shuffled[i];
			shuffled[i] = value;
			shuffled[i + 256] = value;
		}
	}

	static BetaNoise[] octaves(RandomSource random, int count) {
		BetaNoise[] octaves = new BetaNoise[count];
		for (int i = 0; i < count; i++) {
			octaves[i] = new BetaNoise(random);
		}
		return octaves;
	}

	/** Every octave is twice as wide and twice as strong as the one before. */
	static double perlin(BetaNoise[] octaves, double x, double z) {
		double sum = 0;
		double scale = 1;
		for (BetaNoise octave : octaves) {
			sum += octave.perlin(x * scale, z * scale) / scale;
			scale /= 2;
		}
		return sum;
	}

	/** Every octave is twice as strong as the one before, and wider by {@code widening}. */
	static double simplex(BetaNoise[] octaves, double x, double z, double widening) {
		double sum = 0;
		double scale = 1 / 1.5;
		double strength = 0.55;
		for (BetaNoise octave : octaves) {
			sum += octave.simplex(x * scale, z * scale) * strength;
			scale *= widening;
			strength *= 2;
		}
		return sum;
	}

	private double perlin(double x, double z) {
		x += offsetX;
		z += offsetZ;
		int cellX = (int) Math.floor(x);
		int cellZ = (int) Math.floor(z);
		x -= cellX;
		z -= cellZ;
		int west = shuffled[shuffled[cellX & 255]] + (cellZ & 255);
		int east = shuffled[shuffled[(cellX & 255) + 1]] + (cellZ & 255);
		double fadeX = fade(x);
		double north = lerp(fadeX, slope(shuffled[west], x, z), slope(shuffled[east], x - 1, z));
		double south = lerp(fadeX, slope(shuffled[west + 1], x, z - 1), slope(shuffled[east + 1], x - 1, z - 1));
		return lerp(fade(z), north, south);
	}

	/** The corner's slope at y 0 of 3D Perlin noise, which Beta also used for its flat noises. */
	private static double slope(int hash, double x, double z) {
		int corner = hash & 15;
		double first = corner < 8 ? x : 0;
		double second = corner < 4 ? 0 : corner == 12 || corner == 14 ? x : z;
		return ((corner & 1) == 0 ? first : -first) + ((corner & 2) == 0 ? second : -second);
	}

	private double simplex(double x, double z) {
		x += offsetX;
		z += offsetY;
		double skew = (x + z) * SKEW;
		int cellX = (int) Math.floor(x + skew);
		int cellZ = (int) Math.floor(z + skew);
		double unskew = (cellX + cellZ) * UNSKEW;
		x -= cellX - unskew;
		z -= cellZ - unskew;
		int stepX = x > z ? 1 : 0;
		int stepZ = 1 - stepX;
		cellX &= 255;
		cellZ &= 255;
		return 70 * (corner(cellX, cellZ, x, z)
				+ corner(cellX + stepX, cellZ + stepZ, x - stepX + UNSKEW, z - stepZ + UNSKEW)
				+ corner(cellX + 1, cellZ + 1, x - 1 + 2 * UNSKEW, z - 1 + 2 * UNSKEW));
	}

	private double corner(int cellX, int cellZ, double x, double z) {
		double reach = 0.5 - x * x - z * z;
		if (reach < 0) {
			return 0;
		}
		int[] corner = CORNERS[shuffled[cellX + shuffled[cellZ]] % 12];
		return reach * reach * reach * reach * (corner[0] * x + corner[1] * z);
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static double lerp(double t, double from, double to) {
		return from + t * (to - from);
	}
}
