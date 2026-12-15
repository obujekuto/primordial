package obujekuto.primordial.mixin.season;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Animal.class)
public class AnimalMixin {
	/** Animals don't breed in winter. */
	@ModifyReturnValue(method = "canFallInLove", at = @At("RETURN"))
	private boolean primordial$noWinterBreeding(boolean original) {
		return original && Seasons.current(((Animal) (Object) this).level()) != Season.WINTER;
	}

	/** Spring breeding sometimes gives twins. */
	@Inject(method = "spawnChildFromBreeding", at = @At("TAIL"))
	private void primordial$springTwins(ServerLevel level, Animal partner, CallbackInfo ci) {
		Animal self = (Animal) (Object) this;
		if (Seasons.current(level) != Season.SPRING || level.getRandom().nextDouble() >= PrimordialConfig.get().seasons().springTwinChance()) {
			return;
		}
		AgeableMob twin = self.getBreedOffspring(level, partner);
		if (twin != null) {
			twin.setBaby(true);
			twin.snapTo(self.getX(), self.getY(), self.getZ(), 0, 0);
			level.addFreshEntityWithPassengers(twin);
		}
	}
}
