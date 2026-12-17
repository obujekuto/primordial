package obujekuto.primordial.loot;

import obujekuto.primordial.core.config.Range;

public record LootConfig(
		@Range(min = 0, max = 100) double dropMult,
		@Range(min = 0, max = 1) double fatiguePerKill,
		@Range(min = 1, max = 1024) int fatigueRadius,
		@Range(min = 1, max = 10_080) int fatigueMinutes,
		@Range(min = 0, max = 1) double playerDamageShare,
		@Range(min = 0, max = 1) double itemDropChanceMin,
		@Range(min = 0, max = 1) double itemDropChanceMax,
		@Range(min = 0, max = 1) double chestItemChance,
		@Range(min = 1, max = 1000) int ironFromLevel,
		@Range(min = 1, max = 1000) int diamondFromLevel,
		@Range(min = 1, max = 1000) int netheriteFromLevel,
		boolean oreNuggets,
		boolean scrapLootedOnly,
		@Range(min = 1, max = 1000) int tidesDropLevel,
		@Range(min = 0, max = 1) double tidesDropChance,
		@Range(min = 0, max = 64) int tidesScrapFragmentsMin,
		@Range(min = 0, max = 64) int tidesScrapFragmentsMax,
		@Range(min = 1, max = 64) int tidesFragmentsPerShard,
		@Range(min = 1, max = 1000) int resonanceDropLevel,
		@Range(min = 0, max = 1) double resonanceDropChance,
		@Range(min = 0, max = 64) int resonanceScrapFragmentsMin,
		@Range(min = 0, max = 64) int resonanceScrapFragmentsMax,
		@Range(min = 1, max = 64) int resonanceFragmentsPerShard,
		@Range(min = 1, max = 1000) int echoesDropLevel,
		@Range(min = 0, max = 1) double echoesDropChance,
		@Range(min = 0, max = 1) double lowerShardChanceMult,
		@Range(min = 0, max = 64) int echoesScrapFragmentsMin,
		@Range(min = 0, max = 64) int echoesScrapFragmentsMax,
		@Range(min = 1, max = 64) int echoesFragmentsPerShard,
		@Range(min = 0, max = 1) double tidesWholeBase,
		@Range(min = 0, max = 1) double tidesWholePerModifier,
		@Range(min = 0, max = 1) double tidesWholePerLevel,
		@Range(min = 0, max = 1) double resonanceWholeBase,
		@Range(min = 0, max = 1) double resonanceWholePerModifier,
		@Range(min = 0, max = 1) double resonanceWholePerLevel,
		@Range(min = 0, max = 1) double echoesWholeBase,
		@Range(min = 0, max = 1) double echoesWholePerModifier,
		@Range(min = 0, max = 1) double echoesWholePerLevel) {

	/** One shard's values, gathered from its flat config keys. */
	public record ShardValues(int dropLevel, double dropChance, int scrapFragmentsMin, int scrapFragmentsMax, int fragmentsPerShard,
			double wholeBase, double wholePerModifier, double wholePerLevel) {
	}

	public ShardValues shard(Shard shard) {
		return switch (shard) {
			case TIDES -> new ShardValues(tidesDropLevel, tidesDropChance, tidesScrapFragmentsMin, tidesScrapFragmentsMax,
					tidesFragmentsPerShard, tidesWholeBase, tidesWholePerModifier, tidesWholePerLevel);
			case RESONANCE -> new ShardValues(resonanceDropLevel, resonanceDropChance, resonanceScrapFragmentsMin, resonanceScrapFragmentsMax,
					resonanceFragmentsPerShard, resonanceWholeBase, resonanceWholePerModifier, resonanceWholePerLevel);
			case ECHOES -> new ShardValues(echoesDropLevel, echoesDropChance, echoesScrapFragmentsMin, echoesScrapFragmentsMax,
					echoesFragmentsPerShard, echoesWholeBase, echoesWholePerModifier, echoesWholePerLevel);
		};
	}

	/** Modified item drop chance for a mob of this level, before multipliers: rises evenly from level 1 to max. */
	public double itemDropChance(int level, int maxLevel) {
		double share = maxLevel <= 1 ? 1 : Math.clamp((level - 1.0) / (maxLevel - 1), 0, 1);
		return itemDropChanceMin + (itemDropChanceMax - itemDropChanceMin) * share;
	}

	/**
	 * The shard a mob of this level can drop and its chance before multipliers: the highest shard whose drop level
	 * it has reached, with the base chance doubling across the band up to the next shard's level (or max level).
	 */
	public java.util.Optional<java.util.Map.Entry<Shard, Double>> shardDrop(int level, int maxLevel) {
		Shard[] shards = Shard.values();
		for (int i = shards.length - 1; i >= 0; i--) {
			ShardValues values = shard(shards[i]);
			if (level >= values.dropLevel()) {
				int bandEnd = i + 1 < shards.length ? shard(shards[i + 1]).dropLevel() : maxLevel;
				double progress = bandEnd > values.dropLevel() ? Math.clamp((double) (level - values.dropLevel()) / (bandEnd - values.dropLevel()), 0, 1) : 1;
				return java.util.Optional.of(java.util.Map.entry(shards[i], values.dropChance() * (1 + progress)));
			}
		}
		return java.util.Optional.empty();
	}

	/** The shards below the one {@link #shardDrop} gives, each rolled on its own at its base chance × lower_shard_chance_mult. */
	public java.util.Map<Shard, Double> lowerShardDrops(int level, int maxLevel) {
		java.util.Map<Shard, Double> drops = new java.util.EnumMap<>(Shard.class);
		Shard top = shardDrop(level, maxLevel).map(java.util.Map.Entry::getKey).orElse(null);
		for (Shard shard : Shard.values()) {
			if (top != null && shard.ordinal() < top.ordinal()) {
				drops.put(shard, shard(shard).dropChance() * lowerShardChanceMult);
			}
		}
		return drops;
	}
}
