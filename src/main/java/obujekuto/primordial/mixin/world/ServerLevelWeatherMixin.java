package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.UniformInt;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.season.SeasonsConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerLevel.class)
public class ServerLevelWeatherMixin {
	/** Sleeping through the night keeps the weather unless {@code sleep_clears_weather}. */
	@WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;resetWeatherCycle()V"))
	private boolean primordial$keepWeather(ServerLevel level) {
		return PrimordialConfig.get().world().sleepClearsWeather();
	}

	@ModifyExpressionValue(method = "advanceWeatherCycle", at = @At(value = "FIELD",
			target = "Lnet/minecraft/server/level/ServerLevel;RAIN_DURATION:Lnet/minecraft/util/valueproviders/IntProvider;"))
	private IntProvider primordial$rainDuration(IntProvider vanilla) {
		SeasonsConfig config = PrimordialConfig.get().seasons();
		return primordial$days(config.rainMinDays(), config.rainMaxDays());
	}

	/** Clear spells in spring and autumn are shorter by {@code spring_autumn_clear_weather}, so it rains more often. */
	@ModifyExpressionValue(method = "advanceWeatherCycle", at = @At(value = "FIELD",
			target = "Lnet/minecraft/server/level/ServerLevel;RAIN_DELAY:Lnet/minecraft/util/valueproviders/IntProvider;"))
	private IntProvider primordial$rainDelay(IntProvider vanilla) {
		SeasonsConfig config = PrimordialConfig.get().seasons();
		Season season = Seasons.current((ServerLevel) (Object) this);
		double scale = season == null ? 1 : season.clearWeather(config);
		return primordial$days(config.clearMinDays() * scale, config.clearMaxDays() * scale);
	}

	@Unique
	private static IntProvider primordial$days(double min, double max) {
		return UniformInt.of((int) (min * 24000), (int) (max * 24000));
	}
}
