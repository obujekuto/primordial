package obujekuto.primordial.mixin.pet;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import obujekuto.primordial.pet.PetLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {
	/** Naming a tame wolf (name tag or command) keeps its level on the nameplate. */
	@Inject(method = "setCustomName", at = @At("TAIL"))
	private void primordial$petName(Component name, CallbackInfo ci) {
		PetLevels.named((Entity) (Object) this, name);
	}
}
