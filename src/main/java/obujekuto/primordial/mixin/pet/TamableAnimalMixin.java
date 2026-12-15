package obujekuto.primordial.mixin.pet;

import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.pet.PetLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TamableAnimal.class)
public class TamableAnimalMixin {
	@Inject(method = "tame", at = @At("TAIL"))
	private void primordial$keepLevel(Player player, CallbackInfo ci) {
		PetLevels.tamed((TamableAnimal) (Object) this);
	}
}
