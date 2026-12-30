package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ImbueRecipe;
import obujekuto.primordial.brewing.PotionItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ImbueRecipe.class)
public class ImbueRecipeMixin {
	/** Tipped arrows get their name and tooltip. */
	@ModifyReturnValue(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
	private ItemStack primordial$arrows(ItemStack arrows) {
		PotionItems.refresh(arrows);
		return arrows;
	}
}
