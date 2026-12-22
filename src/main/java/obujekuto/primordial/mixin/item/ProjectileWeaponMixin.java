package obujekuto.primordial.mixin.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

/** Multishot's extra arrows are marked as they leave. */
@Mixin({BowItem.class, CrossbowItem.class})
public class ProjectileWeaponMixin {
	@Inject(method = "shootProjectile", at = @At("HEAD"))
	private void primordial$multishotArrow(LivingEntity shooter, Projectile projectile, int index, float power, float uncertainty, float angle,
			LivingEntity target, CallbackInfo ci) {
		if (index > 0 && projectile instanceof AbstractArrow arrow) {
			VanillaRanks.multishotArrow(arrow, ((AbstractArrowAccessor) arrow).primordial$baseDamage());
		}
	}
}
