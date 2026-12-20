package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.advancements.predicates.EnchantmentPredicate;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Predicates naming a vanilla enchantment (blocks' "has Silk Touch" loot, advancements) also match its Primordial copy. */
@Mixin(EnchantmentPredicate.class)
public class EnchantmentPredicateMixin {
	@ModifyExpressionValue(method = "matchesEnchantment", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/ItemEnchantments;getLevel(Lnet/minecraft/core/Holder;)I"))
	private int primordial$copyRank(int level, ItemEnchantments enchantments, Holder<Enchantment> enchantment) {
		return level > 0 ? level : VanillaRanks.copyRank(enchantment, enchantments);
	}
}
