package obujekuto.primordial.rarity;

import obujekuto.primordial.core.config.Range;

public record RarityConfig(
		@Range(min = 0, max = 100) double modifierChanceMult,
		@Range(min = 0, max = 1) double uncommonChanceMin,
		@Range(min = 0, max = 1) double uncommonChanceMax,
		@Range(min = 0, max = 1) double rareChanceMin,
		@Range(min = 0, max = 1) double rareChanceMax,
		@Range(min = 0, max = 1) double epicChanceMin,
		@Range(min = 0, max = 1) double epicChanceMax,
		@Range(min = 1, max = 1000) int rareFromLevel,
		@Range(min = 1, max = 1000) int epicFromLevel,
		@Range(min = 0, max = 100) double rewardMultUncommon,
		@Range(min = 0, max = 100) double rewardMultRare,
		@Range(min = 0, max = 100) double rewardMultEpic,
		boolean epicSpawnWarning,
		boolean epicKillAnnouncement) {
	/** How much more kill XP and drop chance a mob of this rarity gives. */
	public double rewardMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> rewardMultUncommon;
			case RARE -> rewardMultRare;
			case EPIC -> rewardMultEpic;
		};
	}

	/**
	 * A mob's rarity for its level: each tier's chance rises evenly from the level it unlocks at (1 for Uncommon) to max
	 * level, times modifier_chance_mult; Epic is checked first, then Rare, then Uncommon. {@code roll} is uniform in [0, 1).
	 */
	public Rarity rarity(int level, int maxLevel, double roll) {
		double epic = chance(level, maxLevel, epicFromLevel, epicChanceMin, epicChanceMax) * modifierChanceMult;
		double rare = chance(level, maxLevel, rareFromLevel, rareChanceMin, rareChanceMax) * modifierChanceMult;
		double uncommon = chance(level, maxLevel, 1, uncommonChanceMin, uncommonChanceMax) * modifierChanceMult;
		return pick(roll, epic, rare, uncommon);
	}

	/**
	 * The rarity of a dropped or looted modified item: never Common, with Uncommon, Rare and Epic weighted by their
	 * chances at this level, so higher levels give rarer items. {@code roll} is uniform in [0, 1).
	 */
	public Rarity itemRarity(int level, int maxLevel, double roll) {
		double epic = chance(level, maxLevel, epicFromLevel, epicChanceMin, epicChanceMax);
		double rare = chance(level, maxLevel, rareFromLevel, rareChanceMin, rareChanceMax);
		double uncommon = chance(level, maxLevel, 1, uncommonChanceMin, uncommonChanceMax);
		double total = epic + rare + uncommon;
		if (total <= 0) {
			return Rarity.UNCOMMON;
		}
		Rarity rarity = pick(roll * total, epic, rare, uncommon);
		return rarity == Rarity.COMMON ? Rarity.UNCOMMON : rarity;
	}

	/** 0 below {@code from}, then rising evenly from {@code min} at {@code from} to {@code max} at max level. */
	private static double chance(int level, int maxLevel, int from, double min, double max) {
		if (level < from) {
			return 0;
		}
		double share = maxLevel <= from ? 1 : Math.clamp((level - (double) from) / (maxLevel - from), 0, 1);
		return min + (max - min) * share;
	}

	private static Rarity pick(double roll, double epic, double rare, double uncommon) {
		if (roll < epic) {
			return Rarity.EPIC;
		}
		if (roll < epic + rare) {
			return Rarity.RARE;
		}
		return roll < epic + rare + uncommon ? Rarity.UNCOMMON : Rarity.COMMON;
	}
}
