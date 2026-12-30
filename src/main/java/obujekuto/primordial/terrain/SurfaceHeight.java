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

	private record Sampler(DensitySampler density, ColumnCache heights) implements DensitySampler {
		Sampler(DensitySampler density) {
			this(density, new ColumnCache(4));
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
			return heights.get(blockX, blockZ, (x, z) -> {
				int top = top(context, x, HALF, z); // most land is above the middle, which saves reading the rest
				return Math.max(top >= 0 ? top : top(context, x, 0, z), 0);
			});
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
