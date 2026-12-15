package obujekuto.primordial.mixin.season;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.season.SeasonalSnow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockItem.class)
public class BlockItemMixin {
	/** Snow and ice a player places are remembered so spring doesn't melt them. */
	@ModifyReturnValue(method = "placeBlock", at = @At("RETURN"))
	private boolean primordial$rememberPlacedSnow(boolean placed, @Local(argsOnly = true) BlockPlaceContext context,
			@Local(argsOnly = true) BlockState state) {
		if (placed && context.getPlayer() != null && context.getLevel() instanceof ServerLevel level) {
			SeasonalSnow.placed(level, context.getClickedPos(), state);
		}
		return placed;
	}
}
