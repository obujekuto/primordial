package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerLevel;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(ServerLevel.class)
public class ServerLevelWeatherMixin {
	/** Sleeping through the night keeps the weather unless {@code sleep_clears_weather}. */
	@WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;resetWeatherCycle()V"))
	private boolean primordial$keepWeather(ServerLevel level) {
		return PrimordialConfig.get().world().sleepClearsWeather();
	}

	/** A clear spell drawn in spring or autumn is shorter by {@code spring_autumn_clear_weather}, so it rains more often. */
	@ModifyExpressionValue(method = "advanceWeatherCycle", slice = @Slice(from = @At(value = "FIELD",
			target = "Lnet/minecraft/server/level/ServerLevel;RAIN_DELAY:Lnet/minecraft/util/valueproviders/IntProvider;")),
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/valueproviders/IntProvider;sample(Lnet/minecraft/util/RandomSource;)I", ordinal = 0))
	private int primordial$seasonalRain(int clearTicks) {
		Season season = Seasons.current((ServerLevel) (Object) this);
		return season == null ? clearTicks : (int) (clearTicks * season.clearWeather(PrimordialConfig.get().seasons()));
	}
}
