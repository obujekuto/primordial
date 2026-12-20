package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.monster.Creeper;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.rarity.ModifierRolls;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Charged creepers below X add their rank's blast power; at X they are vanilla charged creepers. */
@Mixin(Creeper.class)
public class CreeperMixin {
	@ModifyArg(method = "explodeCreeper", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
			index = 4)
	private float primordial$charged(float radius) {
		Creeper self = (Creeper) (Object) this;
		return MobModifiers.rank(self, "charged") == ModifierRolls.RANKS ? radius : radius + (float) MobModifiers.value(self, "charged");
	}
}
