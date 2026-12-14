package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.BrokenItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	/** Items at 0 durability stay instead of being destroyed. */
	@WrapOperation(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z"))
	private boolean primordial$neverDestroy(ItemStack stack, Operation<Boolean> original) {
		return false;
	}

	@Inject(method = "setDamageValue", at = @At("TAIL"))
	private void primordial$updateBroken(int damage, CallbackInfo ci) {
		BrokenItems.update((ItemStack) (Object) this);
	}
}
