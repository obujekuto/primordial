package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.PlaceOnGroundDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Trees in new chunks drop only {@code leaf_litter} of vanilla's leaf litter around them. */
@Mixin(PlaceOnGroundDecorator.class)
public class PlaceOnGroundDecoratorMixin {
	@WrapWithCondition(method = "attemptToPlaceBlockAbove", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/levelgen/feature/treedecorators/TreeDecorator$Context;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
	private boolean primordial$lessLeafLitter(TreeDecorator.Context context, BlockPos pos, BlockState state) {
		return !state.is(Blocks.LEAF_LITTER) || context.random().nextDouble() < PrimordialConfig.get().world().leafLitter();
	}
}
