package obujekuto.primordial.mixin.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.world.ShearedPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.BlockStateBase.class)
public class BlockStateBaseMixin {
	/** Sheared plants don't grow. */
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void primordial$sheared(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (ShearedPlants.isStopped(level, pos, (BlockState) (Object) this)) {
			ci.cancel();
		}
	}
}
