package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Multishot loads its extra arrows by chance. */
@Mixin(ProjectileWeaponItem.class)
public class MultishotMixin {
	@ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processProjectileCount(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;I)I"))
	private static int primordial$multishot(int count, @Local(argsOnly = true, ordinal = 0) ItemStack weapon, @Local(argsOnly = true) LivingEntity shooter) {
		return count + VanillaRanks.multishotExtra(weapon, shooter.getRandom());
	}
}
