package obujekuto.primordial.brewing;

import obujekuto.primordial.core.config.Range;

public record BrewingConfig(
		@Range(min = 1, max = 1600) int brewSeconds,
		@Range(min = 1, max = 1600) int fueledBrewSeconds,
		@Range(min = 1, max = 99) int potionStack,
		@Range(min = 1, max = 86400) int longSeconds0,
		@Range(min = 1, max = 86400) int longSeconds1,
		@Range(min = 1, max = 86400) int longSeconds2,
		@Range(min = 1, max = 86400) int longSeconds3,
		@Range(min = 1, max = 86400) int shortSeconds0,
		@Range(min = 1, max = 86400) int shortSeconds1,
		@Range(min = 1, max = 86400) int shortSeconds2,
		@Range(min = 1, max = 86400) int shortSeconds3,
		@Range(min = 0, max = 1) double skipOneFailure,
		@Range(min = 0, max = 1) double skipTwoFailure,
		@Range(min = 0, max = 1) double mixTwoFailure,
		@Range(min = 0, max = 1) double mixThreeFailure,
		@Range(min = 0, max = 1) double fuelFailureCut,
		@Range(min = 0, max = 1) double luckFailureCut,
		@Range(min = 0, max = 1000) double cloudWeight,
		@Range(min = 0, max = 1000) double blastWeight,
		@Range(min = 0, max = 1000) double strangeWeight,
		@Range(min = 0, max = 1000) double blastDamage,
		@Range(min = 0, max = 1440) double blastBadLuckMinutes,
		@Range(min = 0, max = 1) double luckLootTwice,
		@Range(min = 0, max = 1) double luckTableRanks) {

	/** Seconds a potion of this duration step (0 to 3) lasts. */
	public int seconds(PotionValues.Length length, int step) {
		if (length == PotionValues.Length.LONG) {
			return switch (step) {
				case 0 -> longSeconds0;
				case 1 -> longSeconds1;
				case 2 -> longSeconds2;
				default -> longSeconds3;
			};
		}
		return switch (step) {
			case 0 -> shortSeconds0;
			case 1 -> shortSeconds1;
			case 2 -> shortSeconds2;
			default -> shortSeconds3;
		};
	}
}
