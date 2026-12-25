package obujekuto.primordial.mixin.mob;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import obujekuto.primordial.mob.MobAttacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Decoys have no life of their own: they don't burn, push, make noise or think. {@link MobAttacks} moves them. */
@Mixin(ServerLevel.class)
public class ServerLevelDecoyMixin {
	@Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
	private void primordial$decoysOnlyFollow(Entity entity, CallbackInfo ci) {
		if (MobAttacks.isDecoy(entity)) {
			ci.cancel();
		}
	}
}
