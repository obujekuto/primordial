package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import obujekuto.primordial.mob.MobModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Homing: Levitation for the modifier's time instead of a shulker's 10 seconds. */
@Mixin(ShulkerBullet.class)
public class ShulkerBulletMixin {
	@ModifyArg(method = "onHitEntity", index = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/effect/MobEffectInstance;<init>(Lnet/minecraft/core/Holder;I)V"))
	private int primordial$homing(int ticks) {
		double seconds = ((ShulkerBullet) (Object) this).getOwner() instanceof LivingEntity owner ? MobModifiers.value(owner, "homing") : 0;
		return seconds > 0 ? (int) Math.round(seconds * 20) : ticks;
	}
}
