package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Quickdraw: a bow reaches full power sooner. */
@Mixin(BowItem.class)
public class BowItemMixin {
	@WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
	private float primordial$quickdraw(int ticks, Operation<Float> original, @Local(argsOnly = true) ItemStack bow) {
		return original.call((int) Math.round(ticks / (1 - ItemEffects.value(bow, "quickdraw"))));
	}
}
