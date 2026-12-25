package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.monster.Creeper;
import obujekuto.primordial.mob.MobModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Charged creepers are vanilla charged creepers, but the config sets their extra blast power instead of doubling it. */
@Mixin(Creeper.class)
public class CreeperMixin {
	@ModifyArg(method = "explodeCreeper", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
			index = 4)
	private float primordial$charged(float radius) {
		Creeper self = (Creeper) (Object) this;
		return MobModifiers.has(self, "charged") ? radius / 2 + (float) MobModifiers.value(self, "charged") : radius;
	}
}
