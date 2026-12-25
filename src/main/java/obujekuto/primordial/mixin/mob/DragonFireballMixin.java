package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.phys.HitResult;
import obujekuto.primordial.mob.MobAttacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draconic mobs' fireballs leave a smaller, shorter cloud than the dragon's. */
@Mixin(DragonFireball.class)
public class DragonFireballMixin {
	@Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
	private void primordial$breath(HitResult hit, CallbackInfo ci) {
		if (MobAttacks.breath((DragonFireball) (Object) this)) {
			ci.cancel();
		}
	}
}
