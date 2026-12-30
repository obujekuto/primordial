package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.HashedStack;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.food.FoodTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Clients report the food they were shown, so that is what a click is checked against; else every click would resend the slot. */
@Mixin(HashedStack.ActualItem.class)
public class HashedStackMixin {
	@WrapOperation(method = "matches", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getComponentsPatch()Lnet/minecraft/core/component/DataComponentPatch;"))
	private DataComponentPatch primordial$asShown(ItemStack stack, Operation<DataComponentPatch> original) {
		return original.call(FoodTooltip.shown(stack));
	}
}
