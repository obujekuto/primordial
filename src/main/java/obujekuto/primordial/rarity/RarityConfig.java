package obujekuto.primordial.rarity;

import obujekuto.primordial.core.config.Range;

/** Mob rarity chances, the rewards of rarer mobs, and the enchantment rank sums at which items reach each rarity. */
public record RarityConfig(
		@Range(min = 0, max = 100) double modifierChanceMult,
		@Range(min = 0, max = 1) double uncommonChance,
		@Range(min = 0, max = 1) double rareChance,
		@Range(min = 0, max = 1) double epicChance,
		@Range(min = 0, max = 1) double legendaryChance,
		@Range(min = 0, max = 100) double rewardMultUncommon,
		@Range(min = 0, max = 100) double rewardMultRare,
		@Range(min = 0, max = 100) double rewardMultEpic,
		@Range(min = 0, max = 100) double rewardMultLegendary,
		@Range(min = 1, max = 1000) int itemRareFrom,
		@Range(min = 1, max = 1000) int itemEpicFrom,
		@Range(min = 1, max = 1000) int itemLegendaryFrom) {
	/** How much more kill XP and drop chance a mob of this rarity gives. */
	public double rewardMult(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> rewardMultUncommon;
			case RARE -> rewardMultRare;
			case EPIC -> rewardMultEpic;
			case LEGENDARY -> rewardMultLegendary;
		};
	}

	/**
	 * A mob's rarity: each tier's chance times the {@code danger} where it spawns and modifier_chance_mult, and Rare and
	 * stronger also times {@code rareOdds} (area fatigue), rarest checked first. Legendary only where {@code legendary}
	 * allows it. {@code roll} is uniform in [0, 1).
	 */
	public Rarity rarity(double danger, double rareOdds, boolean legendary, double roll) {
		double scale = danger * modifierChanceMult;
		double rare = scale * rareOdds;
		double[] chances = {legendary ? legendaryChance * rare : 0, epicChance * rare, rareChance * rare, uncommonChance * scale};
		Rarity[] tiers = {Rarity.LEGENDARY, Rarity.EPIC, Rarity.RARE, Rarity.UNCOMMON};
		double sum = 0;
		for (int i = 0; i < tiers.length; i++) {
			sum += chances[i];
			if (roll < sum) {
				return tiers[i];
			}
		}
		return Rarity.COMMON;
	}

	/** An item's rarity from the sum of its enchantment ranks: Uncommon from 1, then the configured thresholds. */
	public Rarity itemRarity(int rankSum) {
		if (rankSum >= itemLegendaryFrom) {
			return Rarity.LEGENDARY;
		}
		if (rankSum >= itemEpicFrom) {
			return Rarity.EPIC;
		}
		if (rankSum >= itemRareFrom) {
			return Rarity.RARE;
		}
		return rankSum > 0 ? Rarity.UNCOMMON : Rarity.COMMON;
	}

	/** The rank sums an item of this rarity spans, inclusive; Legendary is open-ended. */
	public int[] rankSums(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> new int[] {0, 0};
			case UNCOMMON -> new int[] {1, itemRareFrom - 1};
			case RARE -> new int[] {itemRareFrom, itemEpicFrom - 1};
			case EPIC -> new int[] {itemEpicFrom, itemLegendaryFrom - 1};
			case LEGENDARY -> new int[] {itemLegendaryFrom, Integer.MAX_VALUE};
		};
	}
}
