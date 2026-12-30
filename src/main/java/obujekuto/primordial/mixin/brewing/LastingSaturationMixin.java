package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Thrown Saturation potions give the effect for its time, where vanilla would feed once. */
@Mixin({ThrownSplashPotion.class, AreaEffectCloud.class})
public class LastingSaturationMixin {
	@WrapOperation(method = {"onHitAsPotion", "serverTick"}, require = 1,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffect;isInstantaneous()Z"))
	private boolean primordial$lasts(MobEffect effect, Operation<Boolean> original) {
		return original.call(effect) && effect != MobEffects.SATURATION.value();
	}
}
