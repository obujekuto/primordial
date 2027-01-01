package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.loot.DiamondNuggets;
import obujekuto.primordial.loot.NuggetEconomy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SingleItemRecipe.class)
public class SingleItemRecipeMixin {
	/**
	 * Cooking diamond ore gives a Diamond Nugget; with {@code ore_nuggets}, cooking raw iron, gold or copper (or their
	 * ores) gives one nugget instead of an ingot. Covers furnaces, blast furnaces and the Smelting modifier.
	 */
	@ModifyReturnValue(method = "assemble(Lnet/minecraft/world/item/crafting/SingleRecipeInput;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
	private ItemStack primordial$nuggets(ItemStack result) {
		if (!((Object) this instanceof AbstractCookingRecipe) || !PrimordialConfig.get().systems().loot()) {
			return result;
		}
		if (result.is(Items.DIAMOND)) {
			return DiamondNuggets.nugget(result.getCount());
		}
		if (!NuggetEconomy.active()) {
			return result;
		}
		if (result.is(Items.IRON_INGOT)) {
			return new ItemStack(Items.IRON_NUGGET, result.getCount());
		}
		if (result.is(Items.GOLD_INGOT)) {
			return new ItemStack(Items.GOLD_NUGGET, result.getCount());
		}
		if (result.is(Items.COPPER_INGOT)) {
			return new ItemStack(Items.COPPER_NUGGET, result.getCount());
		}
		return result;
	}
}
