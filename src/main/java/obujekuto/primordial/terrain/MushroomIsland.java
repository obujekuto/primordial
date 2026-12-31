package obujekuto.primordial.terrain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.Interval;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.ScopedDensityBuffer;

/**
 * 1 on islands far out in a large sea, with open water all around them, and 0 elsewhere. An island is never partly 1.
 *
 * @param density above 0 where there is ground
 * @param sea see {@link SeaSize}
 */
public record MushroomIsland(DensityFunction density, DensityFunction sea) implements DensityFunction {
	public static final MapCodec<MushroomIsland> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			DensityFunction.CODEC.fieldOf("density").forGetter(MushroomIsland::density),
			DensityFunction.CODEC.fieldOf("sea").forGetter(MushroomIsland::sea)
	).apply(instance, MushroomIsland::new));
	/** Blocks between the spots where land is looked for. */
	private static final int STEP = 8;
	/** Land this many steps away is still the same island. */
	private static final int GAP = 3;
	/** In spots of land. */
	private static final int SMALLEST = 24;
	/** In steps from end to end. */
	private static final int LONGEST = 40;

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(density.compileSampler(context), sea.compileSampler(context), new ColumnCache(1), new ColumnCache(1));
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
		return new MushroomIsland(rule.rewrite(density), rule.rewrite(sea));
	}

	@Override
	public MapCodec<MushroomIsland> codec() {
		return CODEC;
	}

	private record Sampler(DensitySampler density, DensitySampler sea, ColumnCache grounds, ColumnCache islands) implements DensitySampler {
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
			int stepX = Math.floorDiv(blockX, STEP);
			int stepZ = Math.floorDiv(blockZ, STEP);
			for (int x = stepX; x <= stepX + 1; x++) {
				for (int z = stepZ; z <= stepZ + 1; z++) {
					if (islands.get(x, z, (landX, landZ) -> isFarOut(context, landX, landZ) && isLand(context, landX, landZ) && isIsland(context, landX, landZ) ? 1 : 0) == 1) {
						return 1;
					}
				}
			}
			return 0;
		}

		private boolean isFarOut(SamplerContext context, int stepX, int stepZ) {
			return sea.sampleValue(context, stepX * STEP, 0, stepZ * STEP) >= 0.65F;
		}

		/** Whether there is ground at Y 62, the lowest that isn't under water. */
		private boolean isLand(SamplerContext context, int stepX, int stepZ) {
			return grounds.get(stepX, stepZ, (x, z) -> {
				DensityVolume cell = new DensityVolume(1, 2, 1, x * STEP, 56, z * STEP, 1, 8, 1); // terrain reads the density every 8 blocks
				try (ScopedDensityBuffer densities = context.acquireBuffer(cell)) {
					density.sampleVolume(context, densities, cell);
					return Mth.lerp(6 / 8F, densities.get(0), densities.get(1));
				}
			}) > 0;
		}

		/** Most land is mainland, which a walk over every other spot already tells. */
		private boolean isIsland(SamplerContext context, int startX, int startZ) {
			if (walk(context, startX, startZ, 2, 2).isEmpty()) {
				return false;
			}
			List<ChunkPos> land = walk(context, startX, startZ, GAP, 1);
			float value = land.size() >= SMALLEST ? 1 : 0;
			land.forEach(spot -> islands.put(spot.x(), spot.z(), value));
			return value == 1;
		}

		/**
		 * All land that hangs together, or nothing if it is too long or too near the edge of the sea. Always goes on from the newest
		 * spot, as heading straight out finds that soonest.
		 *
		 * @param reach how many steps away land still hangs together
		 * @param stride steps between the spots to look at
		 */
		private List<ChunkPos> walk(SamplerContext context, int startX, int startZ, int reach, int stride) {
			ChunkPos start = new ChunkPos(startX, startZ);
			Set<ChunkPos> seen = new HashSet<>(Set.of(start));
			List<ChunkPos> land = new ArrayList<>(List.of(start));
			Deque<ChunkPos> ahead = new ArrayDeque<>(land);
			int minX = startX;
			int maxX = startX;
			int minZ = startZ;
			int maxZ = startZ;
			while (!ahead.isEmpty()) {
				ChunkPos spot = ahead.pop();
				minX = Math.min(minX, spot.x());
				maxX = Math.max(maxX, spot.x());
				minZ = Math.min(minZ, spot.z());
				maxZ = Math.max(maxZ, spot.z());
				if (maxX - minX > LONGEST || maxZ - minZ > LONGEST || !isFarOut(context, spot.x(), spot.z())) {
					land.forEach(mainland -> islands.put(mainland.x(), mainland.z(), 0));
					return List.of();
				}
				for (int x = spot.x() - reach; x <= spot.x() + reach; x += stride) {
					for (int z = spot.z() - reach; z <= spot.z() + reach; z += stride) {
						ChunkPos near = new ChunkPos(x, z);
						if (seen.add(near) && isLand(context, x, z)) {
							land.add(near);
							ahead.push(near);
						}
					}
				}
			}
			return land;
		}
	}
}
