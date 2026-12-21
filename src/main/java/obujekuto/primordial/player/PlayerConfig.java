package obujekuto.primordial.player;

import obujekuto.primordial.core.config.Range;

public record PlayerConfig(
		@Range(min = 0.05, max = 1) double ironmanHealthMult,
		boolean elytraFlight,
		@Range(min = 0, max = 1) double elytraFlightSpeed,
		@Range(min = 0, max = 600) double elytraGroundedSeconds,
		@Range(min = 0, max = 10) double pathSpeed) {
}
