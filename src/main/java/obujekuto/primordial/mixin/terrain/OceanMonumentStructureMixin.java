package obujekuto.primordial.mixin.terrain;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import obujekuto.primordial.terrain.BetaTerrain;
import org.spongepowered.asm.mixin.Mixin;

/** Beta's seas are narrow, so a monument that doesn't fit moves to the nearest deep water that has room. */
@Mixin(OceanMonumentStructure.class)
public abstract class OceanMonumentStructureMixin {
	@WrapMethod(method = "findGenerationPoint")
	private Optional<Structure.GenerationStub> primordial$fitIntoSea(Structure.GenerationContext context, Operation<Optional<Structure.GenerationStub>> original) {
		if (!BetaTerrain.isBeta(context.chunkGenerator())) {
			return original.call(context);
		}
		ChunkPos start = context.chunkPos();
		int seaFloor = QuartPos.fromBlock(context.chunkGenerator().getSeaLevel() - 10);
		return ChunkPos.rangeClosed(start, 4)
				.sorted(Comparator.comparingInt(start::distanceSquared))
				.filter(pos -> context.validBiome().test(context.noiseBiomeResolver().getNoiseBiome(
						QuartPos.fromBlock(pos.getMiddleBlockX()), seaFloor, QuartPos.fromBlock(pos.getMiddleBlockZ()))))
				.map(pos -> original.call(new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
						context.climateSampler(), context.noiseBiomeResolver(), context.randomState(), context.structureTemplateManager(),
						context.random(), context.seed(), pos, context.heightAccessor(), context.validBiome())))
				.flatMap(Optional::stream)
				.filter(context::isValidBiome)
				.findFirst();
	}
}
