package obujekuto.primordial.mixin.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LeavesBlock.class)
public class LeavesBlockMixin {
	/** Leaves that lose their last log decay as soon as they notice, instead of on a random tick. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void primordial$instantDecay(BlockState before, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		BlockState state = level.getBlockState(pos);
		if (PrimordialConfig.get().world().instantLeafDecay() && state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)
				&& state.getValue(LeavesBlock.DISTANCE) == LeavesBlock.DECAY_DISTANCE) {
			Block.dropResources(state, level, pos);
			level.removeBlock(pos, false);
		}
	}
}
