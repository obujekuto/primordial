package obujekuto.primordial.level;

import obujekuto.primordial.core.config.Range;

public record LevelsConfig(
		@Range(min = 1, max = 1000) int overworldBase,
		@Range(min = 1, max = 30_000_000) int overworldDistance,
		@Range(min = 1, max = 1000) int netherBase,
		@Range(min = 1, max = 30_000_000) int netherDistance,
		@Range(min = 1, max = 1000) int endBase,
		@Range(min = 1, max = 30_000_000) int endDistance,
		@Range(min = 0, max = 10) double mobHealthPerLevel,
		@Range(min = 0, max = 10) double mobDamagePerLevel,
		@Range(min = 0, max = 10) double mobXpPerLevel,
		@Range(min = 0, max = 10) double weaponDamagePerLevel,
		@Range(min = 0, max = 10) double armorPerLevel,
		@Range(min = 0, max = 1000) int gearLevelAllowance,
		@Range(min = 1, max = 1000) int zoneMinWidth,
		@Range(min = 1, max = 1000) int zoneMaxWidth,
		@Range(min = 1, max = 1_000_000) int zoneMinChunks,
		@Range(min = 1, max = 1_000_000) int zoneMaxChunks,
		@Range(min = 0, max = 1000) int zoneBonusUncommon,
		@Range(min = 0, max = 1000) int zoneBonusRare,
		@Range(min = 0, max = 1000) int zoneBonusVeryRare,
		@Range(min = 0, max = 3600) int bannerDelay,
		@Range(min = 0, max = 1440) int bannerCooldown,
		@Range(min = 0, max = 1000) int grayBase,
		@Range(min = 0, max = 1000) int grayPer10,
		@Range(min = 0, max = 1000) int fullXpBelow,
		@Range(min = 0, max = 10) double xpBonusPerLevel,
		@Range(min = 0, max = 100) double xpBonusCap,
		boolean grayMobDrops,
		@Range(min = -2048, max = 2048) int depthBonusStartY,
		@Range(min = 0, max = 4096) int depthBonusBlocks,
		@Range(min = 0, max = 1000) int depthBonusMax,
		@Range(min = 0, max = 1) double depthLevelSpread) {
}
