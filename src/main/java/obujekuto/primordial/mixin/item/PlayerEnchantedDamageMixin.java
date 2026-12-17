package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.item.GearStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sharpness, Smite, Bane of Arthropods and Impaling grow with the weapon's item level, like its base damage. */
@Mixin(Player.class)
public class PlayerEnchantedDamageMixin {
	@ModifyReturnValue(method = "getEnchantedDamage", at = @At("RETURN"))
	private float primordial$scaleEnchantDamage(float enchanted, @Local(argsOnly = true) float damage) {
		Player player = (Player) (Object) this;
		return damage + GearStats.enchantBonus(enchanted - damage, player.getWeaponItem(), player);
	}
}
