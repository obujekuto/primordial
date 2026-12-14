package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Durable and crossbow Quickdraw, which ride on vanilla's enchantment hooks for the same things. */
@Mixin(EnchantmentHelper.class)
public class ItemEffectsMixin {
	@ModifyReturnValue(method = "processDurabilityChange", at = @At("RETURN"))
	private static int primordial$durable(int loss, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) ItemStack stack) {
		return ItemEffects.durabilityLoss(stack, loss, level.getRandom());
	}

	@ModifyReturnValue(method = "modifyCrossbowChargingTime", at = @At("RETURN"))
	private static float primordial$quickdrawCrossbow(float seconds, @Local(argsOnly = true) ItemStack crossbow) {
		return (float) (seconds * (1 - ItemEffects.value(crossbow, "quickdraw")));
	}
}
