package obujekuto.primordial.season;

import obujekuto.primordial.core.config.Range;

public record SeasonsConfig(
		@Range(min = 20, max = 1000) int seasonDays,
		@Range(min = 0, max = 1) double winterCropGrowth,
		@Range(min = 1, max = 2) double springCropGrowth,
		@Range(min = 0, max = 1) double autumnHarvestBonus,
		@Range(min = 0, max = 1) double springTwinChance,
		@Range(min = 0, max = 1) double winterNightSpawns,
		@Range(min = 0.1, max = 1) double springAutumnClearWeather,
		@Range(min = 0.01, max = 100) double rainMinDays,
		@Range(min = 0.01, max = 100) double rainMaxDays,
		@Range(min = 0.01, max = 100) double clearMinDays,
		@Range(min = 0.01, max = 100) double clearMaxDays,
		boolean seasonalDayLength) {
}
