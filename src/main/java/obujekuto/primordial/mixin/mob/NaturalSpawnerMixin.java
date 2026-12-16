package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.NaturalSpawner;
import obujekuto.primordial.mob.ElementModels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	@Inject(method = "getMobForSpawn", at = @At("RETURN"))
	private static void primordial$markNatural(CallbackInfoReturnable<Mob> cir) {
		if (cir.getReturnValue() != null) {
			ElementModels.markNatural(cir.getReturnValue());
		}
	}
}
