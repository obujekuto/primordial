package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import obujekuto.primordial.brewing.PotionItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PotionContents.class)
public class PotionContentsMixin {
	/** Bottles filled with water and witches' potions; water bottles only stack if they all are alike from the start. */
	@ModifyReturnValue(method = "createItemStack", at = @At("RETURN"))
	private static ItemStack primordial$ours(ItemStack stack) {
		PotionItems.refresh(stack);
		return stack;
	}

	/** Drunk Saturation potions give the effect for its time, where vanilla would feed once. */
	@WrapOperation(method = "lambda$applyToLivingEntity$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffect;isInstantaneous()Z"))
	private static boolean primordial$lasts(MobEffect effect, Operation<Boolean> original) {
		return original.call(effect) && effect != MobEffects.SATURATION.value();
	}
}
