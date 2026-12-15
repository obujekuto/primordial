package obujekuto.primordial.enchanting;

import obujekuto.primordial.core.config.Range;

public record EnchantingConfig(
		@Range(min = 0, max = 1728) int lapis1,
		@Range(min = 0, max = 1728) int lapis2,
		@Range(min = 0, max = 1728) int lapis3,
		@Range(min = 1, max = 64) int repairMaterials,
		@Range(min = 1, max = 255) int maxRank,
		@Range(min = 1, max = 64) int maxEnchantments) {
	/** Lapis cost of enchanting table option 0, 1 or 2. */
	public int lapis(int option) {
		return switch (option) {
			case 0 -> lapis1;
			case 1 -> lapis2;
			default -> lapis3;
		};
	}
}
