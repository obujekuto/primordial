package obujekuto.primordial.mixin.brewing;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.brewing.PotionKind;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Healing and Harming by rank from potions.json; vanilla doubles per level. */
@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
public class HealOrHarmMobEffectMixin {
	@Shadow
	@Final
	private boolean isHarm;

	@Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
	private void primordial$tick(ServerLevel level, LivingEntity mob, int amplifier, CallbackInfoReturnable<Boolean> cir) {
		primordial$apply(level, null, null, mob, amplifier, 1);
		cir.setReturnValue(true);
	}

	@Inject(method = "applyInstantaneousEffect", at = @At("HEAD"), cancellable = true)
	private void primordial$instant(ServerLevel level, Entity source, Entity owner, LivingEntity mob, int amplifier, double scale, CallbackInfo ci) {
		primordial$apply(level, source, owner, mob, amplifier, scale);
		ci.cancel();
	}

	@Unique
	private void primordial$apply(ServerLevel level, Entity source, Entity owner, LivingEntity mob, int amplifier, double scale) {
		if (isHarm == mob.isInvertedHealAndHarm()) {
			mob.heal((float) (PotionKind.HEALING.config().strength(amplifier) * scale));
		} else {
			mob.hurtServer(level, source == null ? mob.damageSources().magic() : mob.damageSources().indirectMagic(source, owner),
					(float) (PotionKind.HARMING.config().strength(amplifier) * scale));
		}
	}
}
