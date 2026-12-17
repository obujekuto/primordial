package obujekuto.primordial.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.rarity.Rarity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LootChanceTest {
	@Test
	void lowerShardTiersStillDropAtAReducedChance(@TempDir Path dir) throws IOException {
		LootConfig loot = ConfigLoader.load(dir).loot();
		assertTrue(loot.lowerShardDrops(20, 80).isEmpty(), "Tides is the top tier");
		var lower = loot.lowerShardDrops(80, 80);
		assertEquals(java.util.Set.of(Shard.TIDES, Shard.RESONANCE), lower.keySet());
		assertEquals(loot.shard(Shard.TIDES).dropChance() * loot.lowerShardChanceMult(), lower.get(Shard.TIDES), 1e-12);
	}

	@Test
	void shardTierAndChanceFollowLevel(@TempDir Path dir) throws IOException {
		LootConfig loot = ConfigLoader.load(dir).loot();
		assertTrue(loot.shardDrop(9, 80).isEmpty());
		assertEquals(Shard.TIDES, loot.shardDrop(10, 80).orElseThrow().getKey());
		assertEquals(0.01, loot.shardDrop(10, 80).orElseThrow().getValue(), 1e-9);
		assertEquals(0.015, loot.shardDrop(20, 80).orElseThrow().getValue(), 1e-9, "halfway to Resonance");
		assertEquals(Shard.RESONANCE, loot.shardDrop(30, 80).orElseThrow().getKey());
		assertEquals(0.004, loot.shardDrop(80, 80).orElseThrow().getValue(), 1e-9, "Echoes doubled at max level");
	}

	@Test
	void itemDropsAndRarityRiseWithLevel(@TempDir Path dir) throws IOException {
		PrimordialConfig config = ConfigLoader.load(dir);
		assertEquals(0.005, config.loot().itemDropChance(1, 80), 1e-9);
		assertEquals(0.02, config.loot().itemDropChance(80, 80), 1e-9);
		assertEquals(Rarity.UNCOMMON, config.rarity().itemRarity(1, 80, 0.99), "only Uncommon at level 1");
		assertEquals(Rarity.EPIC, config.rarity().itemRarity(80, 80, 0.04), "Epic is 2 of 42 at max level");
		assertEquals(Rarity.RARE, config.rarity().itemRarity(80, 80, 0.2));
		assertEquals(Rarity.UNCOMMON, config.rarity().itemRarity(80, 80, 0.5));
	}
}
