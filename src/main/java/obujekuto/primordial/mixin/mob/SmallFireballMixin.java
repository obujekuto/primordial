package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import obujekuto.primordial.mob.MobAbilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bombardier fireballs hurt what they hit but never set blocks or targets on fire. */
@Mixin(SmallFireball.class)
public class SmallFireballMixin {
	@Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
	private void primordial$bombardEntity(EntityHitResult hit, CallbackInfo ci) {
		SmallFireball self = (SmallFireball) (Object) this;
		if (self.entityTags().contains(MobAbilities.BOMBARD_TAG)) {
			if (hit.getEntity() instanceof LivingEntity target) {
				MobAbilities.bombardHit(self, target);
			}
			ci.cancel();
		}
	}

	@Inject(method = "onHitBlock", at = @At("HEAD"), cancellable = true)
	private void primordial$bombardBlock(BlockHitResult hit, CallbackInfo ci) {
		if (((SmallFireball) (Object) this).entityTags().contains(MobAbilities.BOMBARD_TAG)) {
			ci.cancel();
		}
	}
}
