package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.effect.PoisonMobEffect;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.brewing.EffectStrengths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PoisonMobEffect.class)
public class PoisonMobEffectMixin {
	@Inject(method = "shouldApplyEffectTickThisTick", at = @At("HEAD"), cancellable = true)
	private void primordial$interval(int tickCount, int amplifier, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(tickCount % EffectStrengths.poisonTicks(amplifier) == 0);
	}

	@ModifyArg(method = "applyEffectTick", index = 2, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private float primordial$damage(float damage, @Local(argsOnly = true) LivingEntity mob, @Local(argsOnly = true) int amplifier) {
		return EffectStrengths.poisonDamage(amplifier, mob.getHealth());
	}
}
