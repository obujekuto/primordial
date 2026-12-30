package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import obujekuto.primordial.brewing.EffectStrengths;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Saturation from a potion lasts and feeds now and then; the few ticks of a suspicious stew still feed every tick. */
@Mixin(MobEffectInstance.class)
public class SaturationMixin {
	@Unique
	private static final int LASTING_TICKS = 200;
	@Shadow
	@Final
	private Holder<MobEffect> effect;
	@Shadow
	private int duration;
	@Unique
	private boolean primordial$lasting;

	@WrapOperation(method = "tickServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffect;shouldApplyEffectTickThisTick(II)Z"))
	private boolean primordial$feedNowAndThen(MobEffect type, int tickCount, int amplifier, Operation<Boolean> original) {
		if (!effect.is(MobEffects.SATURATION)) {
			return original.call(type, tickCount, amplifier);
		}
		primordial$lasting |= duration > LASTING_TICKS;
		return primordial$lasting ? tickCount % EffectStrengths.saturationTicks(amplifier) == 0 : original.call(type, tickCount, amplifier);
	}
}
