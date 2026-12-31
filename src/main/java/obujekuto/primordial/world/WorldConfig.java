package obujekuto.primordial.world;

import obujekuto.primordial.core.config.Range;

public record WorldConfig(
		boolean rightClickHarvest,
		boolean doubleDoors,
		boolean instantLeafDecay,
		@Range(min = 0, max = 1) double leafLitter,
		boolean berryBushesHurt,
		boolean endermanGriefing,
		@Range(min = 0, max = 1000) int phantomSpawnWeight,
		boolean phantomInsomnia,
		boolean dragonElytra,
		boolean sleepClearsWeather,
		@Range(min = 1, max = 99) int soupStack,
		@Range(min = 1, max = 1440) double dayMinutes,
		@Range(min = 1, max = 1440) double nightMinutes,
		boolean anvilFreeRepairs,
		boolean anvilNeverTooExpensive,
		@Range(min = 0, max = 1) double killerBunnyChance,
		@Range(min = 0, max = 1) double killerBunnyMinDanger,
		@Range(min = 0, max = 1) double witherSkeletonBowChance,
		@Range(min = 0, max = 1) double skeletonSwordChance,
		boolean dogsKeepUp,
		boolean dogArmorMending,
		boolean betaTerrain) {
}
