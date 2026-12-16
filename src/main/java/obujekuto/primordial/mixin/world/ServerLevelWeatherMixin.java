package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerLevel;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
public class ServerLevelWeatherMixin {
	/** Sleeping through the night keeps the weather unless {@code sleep_clears_weather}. */
	@WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;resetWeatherCycle()V"))
	private boolean primordial$keepWeather(ServerLevel level) {
		return PrimordialConfig.get().world().sleepClearsWeather();
	}
}
