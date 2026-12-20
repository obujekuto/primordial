package obujekuto.primordial.mixin.mob;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.mob.MobModifiers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Infested, Oozing, Weaving and Windcharged mob modifiers trigger their effect by chance at their rank; the on-death ones
 * only when a player killed the mob.
 */
@Mixin(MobEffectInstance.class)
public class MobEffectChanceMixin {
	@Shadow
	@Final
	private Holder<MobEffect> effect;

	@Inject(method = "onMobHurt", at = @At("HEAD"), cancellable = true)
	private void primordial$hurtChance(ServerLevel level, LivingEntity mob, DamageSource source, float damage, CallbackInfo ci) {
		if (!MobModifiers.innateEffectTriggers(mob, effect, false)) {
			ci.cancel();
		}
	}

	@Inject(method = "onMobRemoved", at = @At("HEAD"), cancellable = true)
	private void primordial$deathChance(ServerLevel level, LivingEntity mob, Entity.RemovalReason reason, CallbackInfo ci) {
		if (!MobModifiers.innateEffectTriggers(mob, effect, true)) {
			ci.cancel();
		}
	}
}
