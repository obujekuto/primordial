package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Infinity saves arrows by chance according to its rank. */
@Mixin(EnchantmentHelper.class)
public class AmmoUseMixin {
	@ModifyReturnValue(method = "processAmmoUse", at = @At("RETURN"))
	private static int primordial$infinity(int used, ServerLevel level, ItemStack weapon, ItemStack ammo, int count) {
		return VanillaRanks.ammoUse(weapon, ammo, count, used);
	}
}
