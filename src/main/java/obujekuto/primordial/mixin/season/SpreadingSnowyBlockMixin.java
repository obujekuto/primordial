package obujekuto.primordial.mixin.season;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpreadingSnowyBlock.class)
public class SpreadingSnowyBlockMixin {
	/** Grass blocks live under the two or three layers that bury grass; vanilla turns them to dirt under more than one. */
	@ModifyReturnValue(method = "canStayAlive", at = @At("RETURN"))
	private static boolean primordial$aliveUnderSnow(boolean alive, BlockState state, LevelReader level, BlockPos pos) {
		if (alive) {
			return true;
		}
		BlockState above = level.getBlockState(pos.above());
		return above.is(Blocks.SNOW) && above.getValue(SnowLayerBlock.LAYERS) <= 3;
	}
}
