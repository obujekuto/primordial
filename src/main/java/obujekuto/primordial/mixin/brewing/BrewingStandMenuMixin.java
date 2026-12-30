package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.brewing.PotionItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BrewingStandMenu.class)
public class BrewingStandMenuMixin {
	/** Shift-clicked potions go to the bottle slots; one to mix in is put in the ingredient slot by hand. */
	@WrapOperation(method = "quickMoveStack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean primordial$bottlesFirst(Slot ingredientSlot, ItemStack stack, Operation<Boolean> original) {
		return !PotionItems.isPotion(stack) && original.call(ingredientSlot, stack);
	}
}
