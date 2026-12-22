package obujekuto.primordial.mixin.item;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import obujekuto.primordial.item.ItemEffects;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flame's burn time and Channeling on lightning rods follow their rank; Velocity speeds arrows up without more damage. */
@Mixin(AbstractArrow.class)
public class ArrowMixin {
	@Shadow
	private double baseDamage;
	@Unique
	private boolean primordial$velocityApplied;

	@ModifyVariable(method = "shoot", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float primordial$velocity(float velocity) {
		ItemStack weapon = ((AbstractArrow) (Object) this).getWeaponItem();
		double faster = 1 + (weapon == null ? 0 : ItemEffects.value(weapon, "velocity"));
		// vanilla multiplies arrow damage by speed, so the base drops to keep the hit the same, once per arrow
		if (!primordial$velocityApplied) {
			primordial$velocityApplied = true;
			baseDamage /= faster;
		}
		return (float) (velocity * faster);
	}

	/** Multishot's extra arrows hit through the hurt cooldown the first arrow left. */
	@Inject(method = "onHitEntity", at = @At("HEAD"))
	private void primordial$multishotThroughCooldown(EntityHitResult hit, CallbackInfo ci) {
		if (((AbstractArrow) (Object) this).entityTags().contains(VanillaRanks.MULTISHOT_TAG) && hit.getEntity() instanceof LivingEntity target) {
			target.damageCooldownTime = 0;
		}
	}

	@ModifyArg(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
	private float primordial$flameSeconds(float seconds) {
		return VanillaRanks.flameSeconds((AbstractArrow) (Object) this, seconds);
	}

	@Inject(method = "onHitBlock", at = @At("HEAD"))
	private void primordial$channelingRod(BlockHitResult hit, CallbackInfo ci) {
		if ((Object) this instanceof ThrownTrident trident) {
			VanillaRanks.tridentHitBlock(trident, hit.getBlockPos());
		}
	}
}
