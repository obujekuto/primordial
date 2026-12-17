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
		@Range(min = 0, max = 10) double toughnessPerLevel,
		@Range(min = 0, max = 1000) int gearLevelAllowance,
		@Range(min = 0, max = 1000) int craftedLevelOffset,
		@Range(min = 0, max = 1) double levelGapPerLevel,
		@Range(min = 0, max = 1) double levelGapMax,
		@Range(min = 0, max = 10) double elementDamagePerRank,
		@Range(min = 0, max = 10) double mobElementMult,
		@Range(min = 0, max = 1) double secondaryElementShare,
		@Range(min = 0, max = 1) double physicalMainChance,
		@Range(min = 1, max = 1000) int elementFromLevel,
		@Range(min = 0, max = 1) double resistanceCap,
		@Range(min = 0, max = 1) double thornedMaxFraction,
		@Range(min = 0, max = 1000) double vampiricMaxPerSecond,
		@Range(min = 0, max = 1) double frostAttackSpeed,
		@Range(min = 0, max = 60) double stunSeconds,
		@Range(min = 0, max = 60) double playerStunSeconds,
		@Range(min = 0, max = 600) double stunImmunitySeconds,
		@Range(min = 0, max = 600) double mobStunImmunitySeconds,
		@Range(min = 0, max = 4) int wardingAmplifier,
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
		@Range(min = 0, max = 1) double depthLevelSpread) {
	/** Level scaling compounds: each level above 1 multiplies by 1 + {@code rate}. */
	public static double growth(double rate, int level) {
		return Math.pow(1 + rate, Math.max(0, level - 1));
	}
}
