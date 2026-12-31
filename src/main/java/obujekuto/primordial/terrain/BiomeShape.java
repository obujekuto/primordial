package obujekuto.primordial.terrain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.minecraft.util.Interval;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;

/**
 * Describes Beta land in the terms vanilla picks biomes by, so vanilla's own biome table puts oceans in the sea, beaches on
 * the shore and mountain biomes on the high ground. The noises are vanilla's and only choose among biomes that suit the land.
 *
 * @param height the ground, in blocks
 * @param broadHeight the ground with small bumps smoothed out
 * @param baseHeight see {@link BetaLand}
 * @param sea see {@link SeaSize}
 * @param mushroomIsland see {@link MushroomIsland}
 */
public record BiomeShape(Output output, DensityFunction height, DensityFunction broadHeight, DensityFunction baseHeight, DensityFunction sea,
		DensityFunction mushroomIsland, DensityFunction continents, DensityFunction erosion, DensityFunction ridges) implements DensityFunction {
	public static final MapCodec<BiomeShape> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			Output.CODEC.fieldOf("output").forGetter(BiomeShape::output),
			DensityFunction.CODEC.fieldOf("height").forGetter(BiomeShape::height),
			DensityFunction.CODEC.fieldOf("broad_height").forGetter(BiomeShape::broadHeight),
			DensityFunction.CODEC.fieldOf("base_height").forGetter(BiomeShape::baseHeight),
			DensityFunction.CODEC.fieldOf("sea").forGetter(BiomeShape::sea),
			DensityFunction.CODEC.fieldOf("mushroom_island").forGetter(BiomeShape::mushroomIsland),
			DensityFunction.CODEC.fieldOf("continents").forGetter(BiomeShape::continents),
			DensityFunction.CODEC.fieldOf("erosion").forGetter(BiomeShape::erosion),
			DensityFunction.CODEC.fieldOf("ridges").forGetter(BiomeShape::ridges)
	).apply(instance, BiomeShape::new));

	/** Modern caves and their biomes lie below this height. */
	private static final int CAVES_TOP = 16;
	private static final int DEEP_DARK_TOP = -16;

	public enum Output implements StringRepresentable {
		CONTINENTS, EROSION, RIDGES, DEPTH;

		static final Codec<Output> CODEC = StringRepresentable.fromEnum(Output::values);

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Values from vanilla's biome table: coasts are below -0.11 continents, peaks at 0.67 ridges, flat land at high erosion. */
	private record Shape(float continents, float erosion, float ridges) {
		static Shape of(float height, float broadHeight, float baseHeight, float sea, boolean mushroomIsland, float continents, float erosion, float ridges) {
			float side = Math.signum(ridges);
			if (height < 62) {
				if (sea < 0.5F) {
					return new Shape(0, 0.2F, 0); // river, also for lakes and small seas
				}
				return new Shape(sea < 0.65F ? -0.3F : -0.6F, erosion, ridges); // ocean, deep in the middle
			}
			if (mushroomIsland) {
				return new Shape(-1.1F, erosion, ridges);
			}
			float inland = Math.max(continents < 0 ? continents * -0.7F : continents, 0.04F);
			if (broadHeight >= 97) {
				return new Shape(Math.max(inland, 0.1F), -0.9F, 0.66F * side);
			}
			if (broadHeight >= 90) {
				return new Shape(Math.max(inland, 0.1F), -0.5F, 0.48F * side);
			}
			if (broadHeight >= 73) {
				return erosion > 0 ? new Shape(inland - 0.1F, 0.5F, 0.48F * side) : new Shape(Math.max(inland, 0.1F), -0.3F, 0.48F * side);
			}
			if (height <= 65 && baseHeight < 66) {
				if (erosion < -0.45F && sea >= 0.25F) {
					return new Shape(-0.15F, -0.5F, -0.35F); // stony shore
				}
				if (ridges > 0.15F) {
					return new Shape(-0.15F, 0.25F, -0.35F); // beach
				}
			}
			if (height <= 67 && erosion > 0.3F) {
				return new Shape(inland, 0.8F, 0.35F * side); // swamp
			}
			return new Shape(inland, 0.25F, 0.35F * side);
		}
	}

	private float value(Shape shape, float height, float erosion, int blockY) {
		boolean deepDark = blockY < DEEP_DARK_TOP && erosion < -0.6F + (DEEP_DARK_TOP - blockY) * 0.0055F; // wider further down
		return switch (output) {
			case CONTINENTS -> shape.continents;
			case EROSION -> deepDark ? erosion : shape.erosion;
			case RIDGES -> shape.ridges;
			case DEPTH -> blockY >= CAVES_TOP ? Math.min((height - blockY) / 128, 0.1F)
					: deepDark ? 1.1F
					: 0.2F + 0.7F * (CAVES_TOP - blockY) / (CAVES_TOP + 64);
		};
	}

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(this, height.compileSampler(context), broadHeight.compileSampler(context), baseHeight.compileSampler(context), sea.compileSampler(context),
				mushroomIsland.compileSampler(context), continents.compileSampler(context), erosion.compileSampler(context), ridges.compileSampler(context));
	}

	@Override
	public Interval range() {
		return output == Output.DEPTH ? Interval.of(-3, 1.1F) : Interval.encapsulating(Interval.of(-1.1F, 1), Interval.encapsulating(
				continents.range(), Interval.encapsulating(erosion.range(), ridges.range())));
	}

	@Override
	public int domainAxes() {
		return output == Output.EROSION || output == Output.DEPTH ? ALL_AXES : AXIS_X | AXIS_Z;
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return new BiomeShape(output, rule.rewrite(height), rule.rewrite(broadHeight), rule.rewrite(baseHeight), rule.rewrite(sea),
				rule.rewrite(mushroomIsland), rule.rewrite(continents), rule.rewrite(erosion), rule.rewrite(ridges));
	}

	@Override
	public MapCodec<BiomeShape> codec() {
		return CODEC;
	}

	private record Sampler(BiomeShape function, DensitySampler height, DensitySampler broadHeight, DensitySampler baseHeight, DensitySampler sea,
			DensitySampler mushroomIsland, DensitySampler continents, DensitySampler erosion, DensitySampler ridges) implements DensitySampler {
		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
			DensityVolume flat = new DensityVolume(volume.sizeX(), 1, volume.sizeZ(), volume.minBlockX(), 0, volume.minBlockZ(),
					volume.stepBlockX(), 1, volume.stepBlockZ());
			try (ScopedDensityBuffer heights = context.acquireBuffer(flat);
					ScopedDensityBuffer broadHeights = context.acquireBuffer(flat);
					ScopedDensityBuffer baseHeights = context.acquireBuffer(flat);
					ScopedDensityBuffer seas = context.acquireBuffer(flat);
					ScopedDensityBuffer islands = context.acquireBuffer(flat);
					ScopedDensityBuffer continentses = context.acquireBuffer(flat);
					ScopedDensityBuffer erosions = context.acquireBuffer(flat);
					ScopedDensityBuffer ridgeses = context.acquireBuffer(flat)) {
				height.sampleVolume(context, heights, flat);
				broadHeight.sampleVolume(context, broadHeights, flat);
				baseHeight.sampleVolume(context, baseHeights, flat);
				sea.sampleVolume(context, seas, flat);
				mushroomIsland.sampleVolume(context, islands, flat);
				continents.sampleVolume(context, continentses, flat);
				erosion.sampleVolume(context, erosions, flat);
				ridges.sampleVolume(context, ridgeses, flat);
				int index = 0;
				for (int column = 0; column < flat.size(); column++) {
					Shape shape = Shape.of(heights.get(column), broadHeights.get(column), baseHeights.get(column), seas.get(column),
							islands.get(column) == 1, continentses.get(column), erosions.get(column), ridgeses.get(column));
					for (int y = 0; y < volume.sizeY(); y++) {
						buffer.set(index++, function.value(shape, heights.get(column), erosions.get(column), volume.blockY(y)));
					}
				}
			}
		}

		@Override
		public float sampleValue(SamplerContext context, int blockX, int blockY, int blockZ) {
			float ground = height.sampleValue(context, blockX, 0, blockZ);
			float eroded = erosion.sampleValue(context, blockX, 0, blockZ);
			Shape shape = Shape.of(ground, broadHeight.sampleValue(context, blockX, 0, blockZ), baseHeight.sampleValue(context, blockX, 0, blockZ),
					sea.sampleValue(context, blockX, 0, blockZ), mushroomIsland.sampleValue(context, blockX, 0, blockZ) == 1,
					continents.sampleValue(context, blockX, 0, blockZ), eroded, ridges.sampleValue(context, blockX, 0, blockZ));
			return function.value(shape, ground, eroded, blockY);
		}
	}
}
