package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaf litter patches in new chunks keep only {@code leaf_litter} of their blocks. */
@Mixin(SimpleBlockFeature.class)
public class SimpleBlockFeatureMixin {
	@WrapOperation(method = "place", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
	private boolean primordial$lessLeafLitter(WorldGenLevel level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
		if (state.is(Blocks.LEAF_LITTER) && level.getRandom().nextDouble() >= PrimordialConfig.get().world().leafLitter()) {
			return false;
		}
		return original.call(level, pos, state, flags);
	}
}
