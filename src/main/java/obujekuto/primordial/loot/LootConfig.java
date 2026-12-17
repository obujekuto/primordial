package obujekuto.primordial.loot;

import obujekuto.primordial.core.config.Range;

public record LootConfig(
		@Range(min = 0, max = 1) double bookChanceRare,
		@Range(min = 0, max = 1) double bookChanceEpic,
		@Range(min = 0, max = 100) double dropMult,
		@Range(min = 0, max = 1) double fatiguePerKill,
		@Range(min = 1, max = 1024) int fatigueRadius,
		@Range(min = 1, max = 10_080) int fatigueMinutes,
		@Range(min = 0, max = 1) double playerDamageShare,
		@Range(min = 0, max = 1) double chestItemChance,
		boolean oreNuggets) {
}
