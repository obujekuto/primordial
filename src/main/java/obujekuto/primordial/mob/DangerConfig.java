package obujekuto.primordial.mob;

import obujekuto.primordial.core.config.Range;
import obujekuto.primordial.rarity.Rarity;

/** How danger rises with distance from world spawn, how settling makes an area safe and abandoning it dangerous again, how much tougher Rare and stronger mobs are, and where Legendary mobs may appear. */
public record DangerConfig(
		@Range(min = 0.01, max = 1000) double settleHours,
		@Range(min = 0.01, max = 100_000) double abandonHours,
		@Range(min = 0.1, max = 10) double settleCurve,
		@Range(min = 0, max = 64) int spawnSafeRadiusChunks,
		@Range(min = 0, max = 1) double gradientStartDanger,
		@Range(min = 1, max = 30_000_000) int gradientBlocks,
		@Range(min = 0, max = 1) double netherDangerFloor,
		@Range(min = 0, max = 1) double endDangerFloor,
		@Range(min = 1, max = 100) double healthMultRare,
		@Range(min = 1, max = 100) double healthMultEpic,
		@Range(min = 1, max = 100) double healthMultLegendary,
		@Range(min = 1, max = 100) double damageMultRare,
		@Range(min = 1, max = 100) double damageMultEpic,
		@Range(min = 1, max = 100) double damageMultLegendary,
		@Range(min = 0, max = 1) double legendaryMinDanger,
		@Range(min = 0, max = 1000) double legendaryCooldownDays,
		@Range(min = 0, max = 1000) int regionRareCap) {
	/** Max health multiplier of a mob of this rarity; Common and Uncommon mobs keep vanilla health. */
	public double healthMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON, UNCOMMON -> 1;
			case RARE -> healthMultRare;
			case EPIC -> healthMultEpic;
			case LEGENDARY -> healthMultLegendary;
		};
	}

	/** Damage multiplier of a mob of this rarity; Common and Uncommon mobs keep vanilla damage. */
	public double damageMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON, UNCOMMON -> 1;
			case RARE -> damageMultRare;
			case EPIC -> damageMultEpic;
			case LEGENDARY -> damageMultLegendary;
		};
	}
}
