package obujekuto.primordial.rarity;

import obujekuto.primordial.core.config.Range;

public record RarityConfig(
		@Range(min = 0, max = 100) double modifierChanceMult) {
}
