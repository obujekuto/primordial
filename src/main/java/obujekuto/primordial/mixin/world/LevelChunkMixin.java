package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.world.ShearedPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunk.class)
public class LevelChunkMixin {
	/** A sheared plant is forgotten once another block takes its place. */
	@ModifyExpressionValue(method = "setBlockState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState primordial$forgetSheared(BlockState old, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) BlockState state) {
		if (!old.is(state.getBlock())) {
			ShearedPlants.forget((LevelChunk) (Object) this, pos);
		}
		return old;
	}
}
