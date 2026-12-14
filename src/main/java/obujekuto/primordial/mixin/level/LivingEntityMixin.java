package obujekuto.primordial.mixin.level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	/** No Fabric event can change damage, so leveled attackers scale it here. */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float primordial$scaleDamageByLevel(float amount, @Local(argsOnly = true) DamageSource source) {
		return MobLevels.scaleDamage(amount, source);
	}

	/** Vanilla logs every named mob's death; leveled mobs are named only for their nameplate. */
	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
	private boolean primordial$skipNamedDeathLog(LivingEntity entity, Operation<Boolean> original) {
		return original.call(entity) && !entity.hasAttached(PrimordialData.MOB);
	}
}
