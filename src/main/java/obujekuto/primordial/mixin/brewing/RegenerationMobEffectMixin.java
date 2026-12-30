package obujekuto.primordial.mixin.brewing;

import obujekuto.primordial.brewing.EffectStrengths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.effect.RegenerationMobEffect")
public class RegenerationMobEffectMixin {
	@Inject(method = "shouldApplyEffectTickThisTick", at = @At("HEAD"), cancellable = true)
	private void primordial$interval(int tickCount, int amplifier, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(tickCount % EffectStrengths.regenerationTicks(amplifier) == 0);
	}
}
