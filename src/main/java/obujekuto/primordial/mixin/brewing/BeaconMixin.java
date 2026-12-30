package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A full beacon's level II of Speed, Haste and Strength is our rank III, which is as strong. */
@Mixin(BeaconBlockEntity.class)
public class BeaconMixin {
	@ModifyExpressionValue(method = "applyEffects", at = @At(value = "CONSTANT", args = "intValue=1", ordinal = 0))
	private static int primordial$rank(int amplifier, @Local(argsOnly = true, ordinal = 0) Holder<MobEffect> power) {
		return power.is(MobEffects.SPEED) || power.is(MobEffects.HASTE) || power.is(MobEffects.STRENGTH) ? 2 : amplifier;
	}
}
