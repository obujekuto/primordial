package obujekuto.primordial.world;

import obujekuto.primordial.core.config.Range;

public record WorldConfig(
		boolean rightClickHarvest,
		boolean doubleDoors,
		boolean instantLeafDecay,
		@Range(min = 0, max = 1) double leafLitter,
		boolean berryBushesHurt,
		boolean endermanGriefing,
		boolean chargedBreaksBlocks,
		@Range(min = 0, max = 1000) int phantomSpawnWeight,
		boolean phantomInsomnia,
		boolean dragonElytra,
		boolean sleepClearsWeather) {
}
