package obujekuto.primordial.mob;

import obujekuto.primordial.core.config.Range;
import obujekuto.primordial.rarity.Rarity;

/** How danger rises with distance from world spawn, how settling makes an area safe and abandoning it dangerous again, how much tougher Uncommon and stronger mobs and the bosses are, and where Legendary mobs may appear. */
public record DangerConfig(
		@Range(min = 0.01, max = 1000) double settleHours,
		@Range(min = 0.01, max = 100_000) double abandonHours,
		@Range(min = 0.1, max = 10) double settleCurve,
		@Range(min = 0, max = 64) int spawnSafeRadiusChunks,
		@Range(min = 0, max = 1) double gradientStartDanger,
		@Range(min = 1, max = 30_000_000) int gradientBlocks,
		@Range(min = 0, max = 1) double netherDangerFloor,
		@Range(min = 0, max = 1) double endDangerFloor,
		@Range(min = 1, max = 100) double healthMultUncommon,
		@Range(min = 1, max = 100) double healthMultRare,
		@Range(min = 1, max = 100) double healthMultEpic,
		@Range(min = 1, max = 100) double healthMultLegendary,
		@Range(min = 1, max = 1024) double healthMinRare,
		@Range(min = 1, max = 1024) double healthMinEpic,
		@Range(min = 1, max = 1024) double healthMinLegendary,
		@Range(min = 1, max = 1024) double healthEnderDragon,
		@Range(min = 1, max = 1024) double healthWither,
		@Range(min = 1, max = 1024) double healthWarden,
		@Range(min = 0, max = 1000) double damageVindicator,
		@Range(min = 0, max = 1000) double damagePiglinBrute,
		@Range(min = 1, max = 100) double damageMultUncommon,
		@Range(min = 1, max = 100) double damageMultRare,
		@Range(min = 1, max = 100) double damageMultEpic,
		@Range(min = 1, max = 100) double damageMultLegendary,
		@Range(min = 0, max = 1) double damageEveningUncommon,
		@Range(min = 0, max = 1) double damageEveningRare,
		@Range(min = 0, max = 1) double damageEveningEpic,
		@Range(min = 0, max = 1) double damageEveningLegendary,
		@Range(min = 0, max = 1) double damageMinStep,
		@Range(min = 0, max = 1) double legendaryMinDanger,
		@Range(min = 0, max = 1000) double legendaryCooldownDays,
		@Range(min = 0, max = 1000) int regionRareCap) {
	/** Max health multiplier of a mob of this rarity; Common mobs keep vanilla health. */
	public double healthMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> healthMultUncommon;
			case RARE -> healthMultRare;
			case EPIC -> healthMultEpic;
			case LEGENDARY -> healthMultLegendary;
		};
	}

	/** Least max health of a mob of this rarity, before its modifiers; none for Common and Uncommon mobs. */
	public double healthMin(Rarity rarity) {
		return switch (rarity) {
			case COMMON, UNCOMMON -> 0;
			case RARE -> healthMinRare;
			case EPIC -> healthMinEpic;
			case LEGENDARY -> healthMinLegendary;
		};
	}

	/** Damage multiplier of a mob of this rarity; Common mobs keep their own damage. */
	public double damageMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> damageMultUncommon;
			case RARE -> damageMultRare;
			case EPIC -> damageMultEpic;
			case LEGENDARY -> damageMultLegendary;
		};
	}

	/** How far a mob of this rarity is pulled toward its target hit in damage_targets.json: 0 not at all, 1 all the way. */
	public double damageEvening(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 0;
			case UNCOMMON -> damageEveningUncommon;
			case RARE -> damageEveningRare;
			case EPIC -> damageEveningEpic;
			case LEGENDARY -> damageEveningLegendary;
		};
	}
}
