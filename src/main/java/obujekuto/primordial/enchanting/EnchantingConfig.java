package obujekuto.primordial.enchanting;

import obujekuto.primordial.core.config.Range;

public record EnchantingConfig(
		@Range(min = 1, max = 255) int maxRank,
		@Range(min = 1, max = 64) int maxEnchantments,
		@Range(min = 1, max = 255) int tradeRank,
		@Range(min = 0.01, max = 100) double tableLevelsPerRank,
		@Range(min = 1, max = 255) int tableTopRank,
		@Range(min = 1, max = 255) int tableMiddleRank,
		@Range(min = 1, max = 255) int tableBottomRank,
		@Range(min = 0, max = 1) double tableEnchantabilityBonus,
		@Range(min = 0, max = 39) int anvilCombineLevels,
		@Range(min = 0, max = 39) int anvilHighRankLevels,
		@Range(min = 0, max = 39) int anvilMoveLevels) {
}
