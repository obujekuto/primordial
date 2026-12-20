package obujekuto.primordial.patrol;

import obujekuto.primordial.core.config.Range;

/** Caps and rules for who joins a pillager patrol. Set in patrols.json, from the Patrols sheet. */
public record PatrolsConfig(
		@Range(min = 0, max = 16) int maxSpellcasters,
		@Range(min = 0, max = 16) int maxRavagers,
		@Range(min = 0, max = 16) int maxHeavy,
		@Range(min = 0, max = 1) double evokerTotemChance,
		boolean ravagerRider,
		boolean rollRarity) {
}
