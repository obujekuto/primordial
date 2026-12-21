package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import obujekuto.primordial.mob.MobModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Projectile.class)
public class ProjectileMixin {
	/** Sharpshooter: less spread on everything the mob shoots. */
	@ModifyVariable(method = "shoot", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float primordial$sharpshooterAim(float inaccuracy) {
		return ((Projectile) (Object) this).getOwner() instanceof LivingEntity owner
				? (float) (inaccuracy * (1 - MobModifiers.value(owner, "sharpshooter"))) : inaccuracy;
	}
}
