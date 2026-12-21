package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.PlaceOnGroundDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only {@code leaf_litter} of the trees in new chunks get leaf litter around them; the rest get none. */
@Mixin(PlaceOnGroundDecorator.class)
public class PlaceOnGroundDecoratorMixin {
	@Unique
	private static final ThreadLocal<Boolean> primordial$litter = ThreadLocal.withInitial(() -> true);

	@Inject(method = "place", at = @At("HEAD"))
	private void primordial$rollTree(TreeDecorator.Context context, CallbackInfo ci) {
		primordial$litter.set(context.random().nextDouble() < PrimordialConfig.get().world().leafLitter());
	}

	@WrapWithCondition(method = "attemptToPlaceBlockAbove", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/feature/treedecorators/TreeDecorator$Context;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
	private boolean primordial$lessLeafLitter(TreeDecorator.Context context, BlockPos pos, BlockState state) {
		return !state.is(Blocks.LEAF_LITTER) || primordial$litter.get();
	}
}
