package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.context.UseOnContext;
import obujekuto.primordial.world.ShearedPlants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShearsItem.class)
public class ShearsItemMixin {
	/** Shears stop more plants than kelp and the vanilla vines from growing, and all of them show it with particles. */
	@ModifyReturnValue(method = "useOn", at = @At("RETURN"))
	private InteractionResult primordial$stopGrowth(InteractionResult result, @Local(argsOnly = true) UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return result;
		}
		if (result.consumesAction()) {
			ShearedPlants.showStopped(level, context.getClickedPos());
			return result;
		}
		return ShearedPlants.shear(level, context) ? InteractionResult.SUCCESS_SERVER : result;
	}
}
