package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.world.ShearedPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.animal.bee.Bee$BeeGrowCropGoal")
public class BeeGrowCropGoalMixin {
	/** Bees see no crop where a sheared one stands, so they don't grow it. */
	@WrapOperation(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState primordial$skipSheared(Level level, BlockPos pos, Operation<BlockState> original) {
		BlockState state = original.call(level, pos);
		return ShearedPlants.isStopped((ServerLevel) level, pos, state) ? Blocks.AIR.defaultBlockState() : state;
	}
}
