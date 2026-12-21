package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceWithEnchantedBonusCondition;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.injection.At;

/** Looting's rare drop chance use the rank's fractional level. */
@Mixin(LootItemRandomChanceWithEnchantedBonusCondition.class)
public class EnchantedChanceMixin {
	@Shadow
	@Final
	private Holder<Enchantment> enchantment;

	@ModifyExpressionValue(method = "test", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/LivingEntity;)I"))
	private int primordial$fractionalLevel(int level, @Local(argsOnly = true) LootContext context) {
		return VanillaRanks.rolledLevel(enchantment, level, context.getRandom());
	}
}
