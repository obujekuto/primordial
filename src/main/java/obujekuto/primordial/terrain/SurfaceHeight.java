package obujekuto.primordial.terrain;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.op.SliceFunction;

/** The highest solid block of {@code density} between Y 0 and 128, with the density read every 8 blocks as terrain does. */
public record SurfaceHeight(DensityFunction density) implements DensityFunction {
	public static final MapCodec<SurfaceHeight> CODEC = DensityFunction.CODEC.fieldOf("density").xmap(SurfaceHeight::new, SurfaceHeight::density);
	private static final int CELL = 8;
	private static final int HALF = 64;

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new SliceFunction.YSampler(new Sampler(density.compileSampler(context)), 0);
	}

	@Override
	public Interval range() {
		return Interval.of(0, 2 * HALF);
	}

	@Override
	public int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return new SurfaceHeight(rule.rewrite(density));
	}

	@Override
	public MapCodec<SurfaceHeight> codec() {
		return CODEC;
	}

	private record Known(int blockX, int blockZ, float height) {
	}

	/** Remembers heights: biomes, structures and water levels ask for the same spots over and over. Threads may overwrite each other's. */
	private record Sampler(DensitySampler density, Known[] known) implements DensitySampler {
		Sampler(DensitySampler density) {
			this(density, new Known[1 << 16]);
		}

		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
			int index = 0;
			for (int x = 0; x < volume.sizeX(); x++) {
				for (int z = 0; z < volume.sizeZ(); z++) {
					buffer.set(index++, sampleValue(context, volume.blockX(x), 0, volume.blockZ(z)));
				}
			}
		}

		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			int slot = Math.floorDiv(blockX, 4) & 255 | (Math.floorDiv(blockZ, 4) & 255) << 8;
			Known found = known[slot];
			if (found == null || found.blockX != blockX || found.blockZ != blockZ) {
				int top = top(context, blockX, HALF, blockZ); // most land is above the middle, which saves reading the rest
				found = new Known(blockX, blockZ, Math.max(top >= 0 ? top : top(context, blockX, 0, blockZ), 0));
				known[slot] = found;
			}
			return found.height;
		}

		/** The highest solid block in the half that starts at {@code minY}, or -1. */
		private int top(SamplerContext context, int blockX, int minY, int blockZ) {
			DensityVolume half = new DensityVolume(1, HALF / CELL + 1, 1, blockX, minY, blockZ, 1, CELL, 1);
			try (ScopedDensityBuffer densities = context.acquireBuffer(half)) {
				density.sampleVolume(context, densities, half);
				for (int cell = HALF / CELL - 1; cell >= 0; cell--) {
					float below = densities.get(cell);
					float above = densities.get(cell + 1);
					for (int y = CELL - 1; y >= 0; y--) {
						if (below + (above - below) * y / CELL > 0) {
							return minY + cell * CELL + y;
						}
					}
				}
			}
			return -1;
		}
	}
}
