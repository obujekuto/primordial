package obujekuto.primordial.enchanting;

import obujekuto.primordial.core.config.Range;

public record EnchantingConfig(
		@Range(min = 0, max = 1728) int lapis1,
		@Range(min = 0, max = 1728) int lapis2,
		@Range(min = 0, max = 1728) int lapis3,
		@Range(min = 0, max = 64) int repairMaterials) {
}
