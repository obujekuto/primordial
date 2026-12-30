package obujekuto.primordial.mixin.terrain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import obujekuto.primordial.terrain.BetaTerrain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Beta's seas are narrow, so a monument that doesn't fit moves to the nearest deep water that has room. The sea floor must lie low
 * all around it, as a monument clears its whole square up to the surface and would cut straight walls into shallows.
 */
@Mixin(OceanMonumentStructure.class)
public abstract class OceanMonumentStructureMixin {
	/** Chunks. The game only looks for structures up to 8 chunks away, and a monument reaches 2 chunks from its middle. */
	@Unique
	private static final int PRIMORDIAL$MOVE = 5;
	/** Highest sea floor, in blocks below the surface. */
	@Unique
	private static final int PRIMORDIAL$DEPTH = 16;

	@WrapMethod(method = "findGenerationPoint")
	private Optional<Structure.GenerationStub> primordial$fitIntoSea(Structure.GenerationContext context, Operation<Optional<Structure.GenerationStub>> original) {
		if (!BetaTerrain.isBeta(context.chunkGenerator())) {
			return original.call(context);
		}
		ChunkPos start = context.chunkPos();
		int seaFloor = QuartPos.fromBlock(context.chunkGenerator().getSeaLevel() - 10);
		return ChunkPos.rangeClosed(start, PRIMORDIAL$MOVE)
				.sorted(Comparator.comparingInt(start::distanceSquared))
				.filter(pos -> context.validBiome().test(context.noiseBiomeResolver().getNoiseBiome(
						QuartPos.fromBlock(pos.getMiddleBlockX()), seaFloor, QuartPos.fromBlock(pos.getMiddleBlockZ()))))
				.filter(pos -> primordial$isDeepAround(context, pos))
				.map(pos -> original.call(new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
						context.climateSampler(), context.noiseBiomeResolver(), context.randomState(), context.structureTemplateManager(),
						context.random(), context.seed(), pos, context.heightAccessor(), context.validBiome())))
				.flatMap(Optional::stream)
				.filter(context::isValidBiome)
				.findFirst();
	}

	@Unique
	private static boolean primordial$isDeepAround(Structure.GenerationContext context, ChunkPos pos) {
		for (int x = -32; x <= 32; x += 8) {
			for (int z = -32; z <= 32; z += 8) {
				int floor = context.chunkGenerator().getFirstOccupiedHeight(pos.getMinBlockX() + x, pos.getMinBlockZ() + z,
						Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
				if (floor > context.chunkGenerator().getSeaLevel() - PRIMORDIAL$DEPTH) {
					return false;
				}
			}
		}
		return true;
	}
}
