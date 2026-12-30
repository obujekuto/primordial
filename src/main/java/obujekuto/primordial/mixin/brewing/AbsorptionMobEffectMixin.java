package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.brewing.PotionKind;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets = "net.minecraft.world.effect.AbsorptionMobEffect")
public class AbsorptionMobEffectMixin {
	@ModifyArg(method = "onEffectStarted", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V"))
	private float primordial$hearts(float vanilla, @Local(argsOnly = true) LivingEntity mob, @Local(argsOnly = true) int amplifier) {
		return Math.max(mob.getAbsorptionAmount(), (float) PotionKind.ABSORPTION.config().strength(amplifier));
	}
}
