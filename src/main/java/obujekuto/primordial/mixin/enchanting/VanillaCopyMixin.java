package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.providers.EnchantmentProvider;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vanilla code that asks for a vanilla enchantment's level (Fortune and Looting in loot tables) gets its Primordial
 * copy's rank, and gear that enchantment providers enchant (mob spawn equipment, raiders, the Enderman's Silk Touch)
 * gets the copies.
 */
@Mixin(EnchantmentHelper.class)
public class VanillaCopyMixin {
	@ModifyReturnValue(method = "getItemEnchantmentLevel", at = @At("RETURN"))
	private static int primordial$copyRank(int level, Holder<Enchantment> enchantment, ItemInstance piece) {
		return level > 0 ? level : VanillaRanks.copyRank(enchantment, piece.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
	}

	@Inject(method = "enchantItemFromProvider", at = @At("TAIL"))
	private static void primordial$copies(ItemStack stack, HolderGetter.Provider registries, ResourceKey<EnchantmentProvider> provider,
			DifficultyInstance difficulty, RandomSource random, CallbackInfo ci) {
		VanillaRanks.convert(stack, registries);
	}
}
