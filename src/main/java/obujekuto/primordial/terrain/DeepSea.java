package obujekuto.primordial.terrain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Interval;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Lowers the floor of large seas, as Beta's are too shallow for ocean structures. Land, coasts and small water stay as they are.
 *
 * @param land Beta's density, to be read every {@value #CELL} blocks of height
 * @param sea see {@link SeaSize}
 */
public record DeepSea(DensityFunction land, DensityFunction sea) implements DensityFunction {
	public static final MapCodec<DeepSea> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			DensityFunction.CODEC.fieldOf("land").forGetter(DeepSea::land),
			DensityFunction.CODEC.fieldOf("sea").forGetter(DeepSea::sea)
	).apply(instance, DeepSea::new));
	private static final int CELL = 8;
	/** Blocks between the columns that land is made from. */
	private static final int SPACING = 4;
	/** The first read height above the water. */
	private static final int ABOVE_SEA = 64;
	/** Floors from here up belong to the coast. */
	private static final float COAST = 61;
	/** How much deeper the floor gets where Beta's is {@link #FULL_DEPTH} blocks below the coast or more. */
	private static final float DEEPENING = 24;
	private static final float FULL_DEPTH = 2;
	/** Blocks the lowering may grow per block away from the coast. */
	private static final float SLOPE = 2;

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(land.compileSampler(context), sea.compileSampler(context), new ColumnCache(SPACING), new ColumnCache(SPACING), new ColumnCache(SPACING), new ColumnCache(SPACING));
	}

	@Override
	public Interval range() {
		return Interval.encapsulating(land.range(), Interval.of(-64, 64));
	}

	@Override
	public int domainAxes() {
		return ALL_AXES;
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return new DeepSea(rule.rewrite(land), rule.rewrite(sea));
	}

	@Override
	public MapCodec<DeepSea> codec() {
		return CODEC;
	}

	/**
	 * @param aboveSea the density at {@link #ABOVE_SEA}, above 0 on land
	 * @param betaFloors heights of Beta's sea floor, or {@link #ABOVE_SEA} on land
	 * @param sinks how much each spot would be lowered on its own
	 * @param floors heights of the lowered floor, or {@link #ABOVE_SEA} where it stays
	 */
	private record Sampler(DensitySampler land, DensitySampler sea, ColumnCache aboveSea, ColumnCache betaFloors, ColumnCache sinks,
			ColumnCache floors) implements DensitySampler {
		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
			land.sampleVolume(context, buffer, volume);
			int index = 0;
			for (int x = 0; x < volume.sizeX(); x++) {
				for (int z = 0; z < volume.sizeZ(); z++) {
					for (int y = 0; y < volume.sizeY(); y++, index++) {
						buffer.set(index, lowered(context, buffer.get(index), volume.blockX(x), volume.blockY(y), volume.blockZ(z)));
					}
				}
			}
		}

		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			return lowered(context, land.sampleValue(context, blockX, blockY, blockZ), blockX, blockY, blockZ);
		}

		/** The new density is a straight line from the one above the sea, through 0 at the new floor. */
		private float lowered(SamplerContext context, float density, int blockX, int blockY, int blockZ) {
			if (blockY >= ABOVE_SEA || density <= 0) {
				return density;
			}
			float floor = floors.get(blockX, blockZ, (x, z) -> floor(context, x, z));
			return floor == ABOVE_SEA ? density : Math.min(density, aboveSea(context, blockX, blockZ) * (blockY - floor) / (ABOVE_SEA - floor));
		}

		private float aboveSea(SamplerContext context, int blockX, int blockZ) {
			return aboveSea.get(blockX, blockZ, (x, z) -> land.sampleValue(context, x, ABOVE_SEA, z));
		}

		private float betaFloor(SamplerContext context, int blockX, int blockZ) {
			float above = aboveSea(context, blockX, blockZ);
			for (int y = ABOVE_SEA - CELL; y > 0 && above < 0; y -= CELL) {
				float density = land.sampleValue(context, blockX, y, blockZ);
				if (density > 0) {
					return y + CELL * density / (density - above);
				}
				above = density;
			}
			return ABOVE_SEA;
		}

		private float sink(SamplerContext context, int blockX, int blockZ) {
			float largeSea = Math.clamp((sea.sampleValue(context, blockX, 0, blockZ) - 0.35F) * 3, 0, 1);
			if (largeSea == 0) {
				return 0;
			}
			float depth = COAST - betaFloors.get(blockX, blockZ, (x, z) -> betaFloor(context, x, z));
			return largeSea * DEEPENING * (float) Mth.smoothstep(Math.clamp(depth / FULL_DEPTH, 0, 1));
		}

		private float floor(SamplerContext context, int blockX, int blockZ) {
			float sink = sinks.get(blockX, blockZ, (x, z) -> sink(context, x, z));
			int reach = Mth.floor(DEEPENING / SLOPE / SPACING);
			for (int x = -reach; x <= reach && sink > 0; x++) {
				for (int z = -reach; z <= reach; z++) {
					float near = sinks.get(blockX + x * SPACING, blockZ + z * SPACING, (nearX, nearZ) -> sink(context, nearX, nearZ));
					sink = Math.min(sink, near + SLOPE * SPACING * Mth.sqrt(x * x + z * z));
				}
			}
			return sink == 0 ? ABOVE_SEA : betaFloors.get(blockX, blockZ, (x, z) -> betaFloor(context, x, z)) - sink;
		}
	}
}
