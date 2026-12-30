package obujekuto.primordial.terrain;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.Interval;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Tells large seas from small water, by how much of the surroundings lies low: 0 on land and in small water, from 0.5 in a sea
 * about 600 blocks wide or more, 1 in the middle of the largest.
 */
public record SeaSize(DensityFunction baseHeight) implements DensityFunction {
	public static final MapCodec<SeaSize> CODEC = DensityFunction.CODEC.fieldOf("base_height").xmap(SeaSize::new, SeaSize::baseHeight);
	/** Blocks between the measured spots. The rest is blended from the four around it. */
	private static final int STEP = 64;
	/** Distances in steps. */
	private static final int SEA_RADIUS = 6;
	/** A large sea includes the water this near to it, so its bays belong to it. */
	private static final int BAY_RADIUS = 5;
	private static final int NEAR_RADIUS = 2;

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(baseHeight.compileSampler(context), new ColumnCache(1), new ColumnCache(1), new ColumnCache(1));
	}

	@Override
	public Interval range() {
		return Interval.of(0, 1);
	}

	@Override
	public int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return new SeaSize(rule.rewrite(baseHeight));
	}

	@Override
	public MapCodec<SeaSize> codec() {
		return CODEC;
	}

	private record Sampler(DensitySampler baseHeight, ColumnCache low, ColumnCache wide, ColumnCache sizes) implements DensitySampler {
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
			int x = Math.floorDiv(blockX, STEP);
			int z = Math.floorDiv(blockZ, STEP);
			return (float) Mth.lerp2((double) Math.floorMod(blockX, STEP) / STEP, (double) Math.floorMod(blockZ, STEP) / STEP,
					size(context, x, z), size(context, x + 1, z), size(context, x, z + 1), size(context, x + 1, z + 1));
		}

		private float size(SamplerContext context, int stepX, int stepZ) {
			return sizes.get(stepX, stepZ, (centerX, centerZ) -> {
				float near = Math.clamp((lowShare(context, centerX, centerZ, NEAR_RADIUS) - 0.25F) / 0.4F, 0, 1);
				float largest = 0;
				for (int x = -BAY_RADIUS; x <= BAY_RADIUS && near > 0; x++) {
					for (int z = -BAY_RADIUS; z <= BAY_RADIUS; z++) {
						float share = wide.get(centerX + x, centerZ + z, (seaX, seaZ) -> lowShare(context, seaX, seaZ, SEA_RADIUS));
						largest = Math.max(largest, share - 0.15F * (x * x + z * z) / (BAY_RADIUS * BAY_RADIUS));
					}
				}
				return Math.min(near, Math.clamp((largest - 0.42F) / 0.2F, 0, 1));
			});
		}

		/** The share of the circle around a spot whose base height is below the sea. */
		private float lowShare(SamplerContext context, int centerX, int centerZ, int radius) {
			float sum = 0;
			int count = 0;
			for (int x = -radius; x <= radius; x++) {
				for (int z = -radius; z <= radius; z++) {
					if (x * x + z * z <= radius * (radius + 1)) {
						count++;
						sum += low.get(centerX + x, centerZ + z, (stepX, stepZ) ->
								Math.clamp((65 - baseHeight.sampleValue(context, stepX * STEP, 0, stepZ * STEP)) / 6, 0, 1));
					}
				}
			}
			return sum / count;
		}
	}
}
