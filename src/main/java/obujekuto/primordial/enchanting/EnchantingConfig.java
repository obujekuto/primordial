package obujekuto.primordial.enchanting;

import obujekuto.primordial.core.config.Range;

public record EnchantingConfig(
		@Range(min = 1, max = 255) int maxRank,
		@Range(min = 1, max = 64) int maxEnchantments,
		@Range(min = 1, max = 255) int tradeRank) {
}
