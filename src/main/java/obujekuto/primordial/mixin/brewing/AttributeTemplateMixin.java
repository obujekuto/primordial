package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import obujekuto.primordial.brewing.EffectStrengths;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.effect.MobEffect$AttributeTemplate")
public class AttributeTemplateMixin {
	@ModifyReturnValue(method = "create", at = @At("RETURN"))
	private AttributeModifier primordial$strength(AttributeModifier modifier, @Local(argsOnly = true) int amplifier) {
		return EffectStrengths.attribute(modifier, amplifier);
	}
}
