package obujekuto.primordial.mixin.season;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.season.SeasonalSnow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public class ServerLevelSnowMixin {
	/** Seasonal snow follows vanilla's, in the same chunks; random_tick_speed 0 stops both. */
	@Inject(method = "tickChunk", at = @At("HEAD"))
	private void primordial$seasonalSnow(LevelChunk chunk, int tickSpeed, CallbackInfo ci) {
		if (tickSpeed > 0) {
			SeasonalSnow.tick((ServerLevel) (Object) this, chunk);
		}
	}

	/** Runs once a chunk and its neighbours are loaded, right before players get it. */
	@Inject(method = "startTickingChunk", at = @At("TAIL"))
	private void primordial$catchUpSnow(LevelChunk chunk, CallbackInfo ci) {
		SeasonalSnow.catchUp((ServerLevel) (Object) this, chunk);
	}
}
