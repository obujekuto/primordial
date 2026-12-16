package obujekuto.primordial.mixin.item;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.item.GearStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sharpness, Smite, Bane of Arthropods and Impaling grow with the weapon's item level, like its base damage. */
@Mixin(Player.class)
public class PlayerEnchantedDamageMixin {
	@Inject(method = "getEnchantedDamage", at = @At("RETURN"), cancellable = true)
	private void primordial$scaleEnchantDamage(Entity target, float damage, DamageSource source, CallbackInfoReturnable<Float> cir) {
		Player player = (Player) (Object) this;
		cir.setReturnValue(damage + GearStats.enchantBonus(cir.getReturnValueF() - damage, player.getWeaponItem(), player));
	}
}
