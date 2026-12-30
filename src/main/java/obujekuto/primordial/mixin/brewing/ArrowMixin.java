package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.InstantaneousMobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Healing and Harming arrows work at half strength, like a lingering cloud. */
@Mixin(Arrow.class)
public class ArrowMixin {
	@ModifyArg(method = "doPostHurtEffects", index = 0, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/alchemy/PotionContents;forEachEffect(Ljava/util/function/Consumer;F)V"))
	private Consumer<MobEffectInstance> primordial$halfInstant(Consumer<MobEffectInstance> vanilla, @Local(argsOnly = true) LivingEntity target) {
		Arrow self = (Arrow) (Object) this;
		return effect -> {
			if (effect.getEffect().value() instanceof InstantaneousMobEffect instant
					&& !effect.is(MobEffects.SATURATION) && target.level() instanceof ServerLevel level) {
				instant.applyInstantaneousEffect(level, self, self.getOwner(), target, effect.getAmplifier(), 0.5);
			} else {
				vanilla.accept(effect);
			}
		};
	}
}
