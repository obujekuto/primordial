package obujekuto.primordial.terrain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.util.Interval;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import obujekuto.primordial.mixin.terrain.LegacyRandomSourceAccessor;

/**
 * Where Beta 1.7.3 puts land and sea. {@code pull} is what draws the ground toward its base height, to be added to
 * vanilla's old_blended_noise, which is still Beta's; {@code base_height} is that height in blocks.
 */
public record BetaLand(Output output) implements DensityFunction {
	public static final MapCodec<BetaLand> CODEC = Output.CODEC.fieldOf("output").xmap(BetaLand::new, BetaLand::output);
	/** Beta's density is 128 times vanilla's. */
	private static final double UNIT = 128;
	/** Below this height the sea floor is stretched deeper, so the coasts keep Beta's shape. */
	private static final double DEEPENED_BELOW = 56;
	private static final double DEEPENING = 0.3;

	public enum Output implements StringRepresentable {
		PULL, BASE_HEIGHT;

		static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		RandomSource random = context.createEndIslandRandom(); // the plain world seed, as Beta used it
		long seed = ((LegacyRandomSourceAccessor) random).primordial$seed().get() ^ 0x5DEECE66DL;
		BetaNoise.octaves(random, 16 + 16 + 8 + 4 + 4); // Beta made its 3D and beach noises first
		return new Sampler(output, BetaNoise.octaves(random, 10), BetaNoise.octaves(random, 16),
				BetaNoise.octaves(new LegacyRandomSource(seed * 9871), 4),
				BetaNoise.octaves(new LegacyRandomSource(seed * 39811), 4),
				BetaNoise.octaves(new LegacyRandomSource(seed * 543321), 2));
	}

	@Override
	public Interval range() {
		return output == Output.PULL ? Interval.of(-64, 64) : Interval.of(0, 128);
	}

	@Override
	public int domainAxes() {
		return output == Output.PULL ? ALL_AXES : AXIS_X | AXIS_Z;
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return this;
	}

	@Override
	public MapCodec<BetaLand> codec() {
		return CODEC;
	}

	/** @param baseHeight in cells of 8 blocks */
	private record Column(double baseHeight, double hilliness) {
		float pull(int blockY) {
			double y = blockY;
			if (y < DEEPENED_BELOW) {
				double ocean = Math.clamp((62 - baseHeight * 8) / 2, 0, 1);
				y = DEEPENED_BELOW - (DEEPENED_BELOW - y) * Mth.lerp(ocean, 1, DEEPENING);
			}
			double above = (y / 8 - baseHeight) * 12 / hilliness;
			return (float) (-(above < 0 ? above * 4 : above) / UNIT);
		}
	}

	private record Sampler(Output output, BetaNoise[] hills, BetaNoise[] heights, BetaNoise[] warmth, BetaNoise[] rain, BetaNoise[] blur)
			implements DensitySampler {
		private Column column(int blockX, int blockZ) {
			int x = Math.floorDiv(blockX, 4);
			int z = Math.floorDiv(blockZ, 4);
			double height = BetaNoise.perlin(heights, x * 200.0, z * 200.0) / 8000;
			height = (height < 0 ? height * -0.3 : height) * 3 - 2;
			double hilliness = 0;
			if (height < 0) {
				height = Math.max(height / 2, -1) / 2.8;
			} else {
				height = Math.min(height, 1) / 8;
				hilliness = Math.clamp((BetaNoise.perlin(hills, x * 1.121, z * 1.121) + 256) / 512 * lushness(x * 4, z * 4), 0, 1);
			}
			return new Column(8.5 + height * 17 / 4, hilliness + 0.5);
		}

		/** Beta made cold and dry land flatter. Its climate decides nothing else here. */
		private double lushness(int blockX, int blockZ) {
			double detail = BetaNoise.simplex(blur, blockX * 0.25, blockZ * 0.25, 10 / 17.0) * 1.1 + 0.5;
			double cold = 1 - ((BetaNoise.simplex(warmth, blockX * 0.025, blockZ * 0.025, 0.25) * 0.15 + 0.7) * 0.99 + detail * 0.01);
			double temperature = Math.clamp(1 - cold * cold, 0, 1);
			double humidity = Math.clamp((BetaNoise.simplex(rain, blockX * 0.05, blockZ * 0.05, 1 / 3.0) * 0.15 + 0.5) * 0.998 + detail * 0.002, 0, 1);
			double dry = 1 - temperature * humidity;
			return 1 - dry * dry * dry * dry;
		}

		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
			int index = 0;
			for (int x = 0; x < volume.sizeX(); x++) {
				for (int z = 0; z < volume.sizeZ(); z++) {
					Column column = column(volume.blockX(x), volume.blockZ(z));
					for (int y = 0; y < volume.sizeY(); y++) {
						buffer.set(index++, value(column, volume.blockY(y)));
					}
				}
			}
		}

		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			return value(column(blockX, blockZ), blockY);
		}

		private float value(Column column, int blockY) {
			return output == Output.PULL ? column.pull(blockY) : (float) (column.baseHeight * 8);
		}
	}
}
