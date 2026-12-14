package obujekuto.primordial.temperature;

import obujekuto.primordial.core.config.Range;

public record TemperatureConfig(
		@Range(min = 0, max = 100) double temperatureSpeed,
		@Range(min = 0, max = 100) double wetnessGain,
		@Range(min = 0, max = 100) double temperatureDamage,
		@Range(min = 0.01, max = 1000) double insulationK,
		@Range(min = 0, max = 72_000) int heatStrokeDelay,
		@Range(min = 1, max = 72_000) int heatStrokeInterval,
		@Range(min = 0, max = 1000) double heatStrokeMin,
		@Range(min = 0, max = 1000) double heatStrokeMax,
		@Range(min = 0, max = 3600) int freezingHitSeconds,
		@Range(min = 0, max = 3600) int freezingHitCooldown) {
}
