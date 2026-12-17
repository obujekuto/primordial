package obujekuto.primordial.player;

import obujekuto.primordial.core.config.Range;

public record PlayerConfig(
		@Range(min = 1, max = 1024) int playerHealthMin,
		@Range(min = 1, max = 1024) int playerHealthMax,
		@Range(min = 0, max = 1000) int deathLevelsLost,
		boolean deathKeepProgress,
		@Range(min = 1, max = 1000) int maxLevel,
		@Range(min = 0, max = 1000) int xpVanillaUntil,
		@Range(min = 1, max = 1_000_000) int xpPerLevel,
		@Range(min = 0, max = 1_000_000) int xpStep,
		boolean elytraFlight,
		@Range(min = 0, max = 1) double elytraFlightSpeed,
		@Range(min = 0, max = 600) double elytraGroundedSeconds,
		@Range(min = 0, max = 10) double pathSpeed) {
}
