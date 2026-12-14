package obujekuto.primordial.season;

import obujekuto.primordial.core.config.Range;

public record SeasonsConfig(
		@Range(min = 20, max = 1000) int seasonDays,
		@Range(min = 0, max = 1) double winterCropGrowth,
		boolean seasonalDayLength) {
}
