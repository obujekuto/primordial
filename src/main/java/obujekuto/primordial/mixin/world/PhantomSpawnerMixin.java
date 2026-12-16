package obujekuto.primordial.mixin.world;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PhantomSpawner.class)
public class PhantomSpawnerMixin {
	/** Without {@code phantom_insomnia}, skipping sleep no longer brings phantoms; they spawn naturally instead. */
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void primordial$noInsomnia(ServerLevel level, boolean spawnEnemies, CallbackInfo ci) {
		if (!PrimordialConfig.get().world().phantomInsomnia()) {
			ci.cancel();
		}
	}
}
