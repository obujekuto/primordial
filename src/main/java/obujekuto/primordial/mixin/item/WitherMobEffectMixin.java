package obujekuto.primordial.mixin.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.PoisonMobEffect;
import net.minecraft.world.effect.WitherMobEffect;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.item.Elements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** While an element shows itself as Poison or Wither, its own damage takes the place of the effect's. */
@Mixin({WitherMobEffect.class, PoisonMobEffect.class})
public class WitherMobEffectMixin {
	@Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
	private void primordial$elementDamage(ServerLevel level, LivingEntity mob, int amplifier, CallbackInfoReturnable<Boolean> cir) {
		if (Elements.active(mob, (Object) this instanceof PoisonMobEffect ? Elements.Element.POISON : Elements.Element.WITHER)) {
			cir.setReturnValue(true);
		}
	}
}
