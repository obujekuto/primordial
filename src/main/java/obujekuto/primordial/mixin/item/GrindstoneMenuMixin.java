package obujekuto.primordial.mixin.item;

import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Broken items can't be scrapped: repair first. */
@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {
	@Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
	private void primordial$refuseBroken(ItemStack input, ItemStack additional, CallbackInfoReturnable<ItemStack> cir) {
		if (input.isBroken() || additional.isBroken()) {
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
