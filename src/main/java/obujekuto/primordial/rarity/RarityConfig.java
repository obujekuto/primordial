package obujekuto.primordial.rarity;

import obujekuto.primordial.core.config.Range;

public record RarityConfig(
		@Range(min = 0, max = 100) double modifierChanceMult,
		@Range(min = 0, max = 1) double uncommonChanceMin,
		@Range(min = 0, max = 1) double uncommonChanceMax,
		@Range(min = 0, max = 1) double rareChanceMin,
		@Range(min = 0, max = 1) double rareChanceMax,
		@Range(min = 0, max = 1) double epicChanceMin,
		@Range(min = 0, max = 1) double epicChanceMax) {
	/**
	 * A mob's rarity for its level: each tier's chance rises evenly from level 1 to max level, times
	 * modifier_chance_mult; Epic is checked first, then Rare, then Uncommon. {@code roll} is uniform in [0, 1).
	 */
	public Rarity rarity(int level, int maxLevel, double roll) {
		double share = maxLevel <= 1 ? 1 : Math.clamp((level - 1.0) / (maxLevel - 1), 0, 1);
		double epic = (epicChanceMin + (epicChanceMax - epicChanceMin) * share) * modifierChanceMult;
		double rare = (rareChanceMin + (rareChanceMax - rareChanceMin) * share) * modifierChanceMult;
		double uncommon = (uncommonChanceMin + (uncommonChanceMax - uncommonChanceMin) * share) * modifierChanceMult;
		return pick(roll, epic, rare, uncommon);
	}

	/**
	 * The rarity of a dropped or looted modified item: never Common, with Uncommon, Rare and Epic weighted by their
	 * chances at this level, so higher levels give rarer items. {@code roll} is uniform in [0, 1).
	 */
	public Rarity itemRarity(int level, int maxLevel, double roll) {
		double share = maxLevel <= 1 ? 1 : Math.clamp((level - 1.0) / (maxLevel - 1), 0, 1);
		double epic = epicChanceMin + (epicChanceMax - epicChanceMin) * share;
		double rare = rareChanceMin + (rareChanceMax - rareChanceMin) * share;
		double uncommon = uncommonChanceMin + (uncommonChanceMax - uncommonChanceMin) * share;
		double total = epic + rare + uncommon;
		if (total <= 0) {
			return Rarity.UNCOMMON;
		}
		Rarity rarity = pick(roll * total, epic, rare, uncommon);
		return rarity == Rarity.COMMON ? Rarity.UNCOMMON : rarity;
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
