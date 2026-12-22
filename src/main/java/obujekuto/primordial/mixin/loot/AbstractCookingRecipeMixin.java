package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractCookingRecipe.class)
public class AbstractCookingRecipeMixin {
	/** The furnace recipe book shows the nuggets {@link SingleItemRecipeMixin} gives. */
	@ModifyExpressionValue(method = "display", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/crafting/AbstractCookingRecipe;result()Lnet/minecraft/world/item/ItemStackTemplate;"))
	private ItemStackTemplate primordial$nuggets(ItemStackTemplate result) {
		return ItemStackTemplate.fromNonEmptyStack(((AbstractCookingRecipe) (Object) this).assemble(new SingleRecipeInput(ItemStack.EMPTY)));
	}
}
