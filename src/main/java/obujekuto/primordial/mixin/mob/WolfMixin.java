package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.animal.wolf.Wolf;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobRarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Wolf.class)
public class WolfMixin {
	/** A tamed wolf loses its rarity's minimum health. */
	@Inject(method = "applyTamingSideEffects", at = @At("TAIL"))
	private void primordial$petHealth(CallbackInfo ci) {
		Wolf wolf = (Wolf) (Object) this;
		MobData data = wolf.getAttached(PrimordialData.MOB);
		if (data != null) {
			MobRarity.assign(wolf, data);
		}
	}
}
