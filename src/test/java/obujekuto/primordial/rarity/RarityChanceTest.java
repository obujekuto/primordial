package obujekuto.primordial.rarity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RarityChanceTest {
	@Test
	void chancesScaleWithDanger(@TempDir Path dir) throws IOException {
		RarityConfig config = ConfigLoader.load(dir).rarity();
		assertEquals(Rarity.LEGENDARY, config.rarity(1, 1, true, 0.0019));
		assertEquals(Rarity.EPIC, config.rarity(1, 1, true, 0.0021));
		assertEquals(Rarity.EPIC, config.rarity(1, 1, false, 0.0149), "no Legendary where it isn't allowed");
		assertEquals(Rarity.RARE, config.rarity(1, 1, false, 0.094));
		assertEquals(Rarity.UNCOMMON, config.rarity(1, 1, false, 0.394));
		assertEquals(Rarity.COMMON, config.rarity(1, 1, false, 0.396));
		assertEquals(Rarity.COMMON, config.rarity(0.5, 1, false, 0.2), "half the danger, half the odds");
		assertEquals(Rarity.COMMON, config.rarity(0, 1, true, 0), "a settled chunk only has Common mobs");
	}

	@Test
	void fatigueOnlyLowersRareAndStronger(@TempDir Path dir) throws IOException {
		RarityConfig config = ConfigLoader.load(dir).rarity();
		assertEquals(Rarity.UNCOMMON, config.rarity(1, 0, true, 0), "a fatigued area still has Uncommon mobs");
		assertEquals(Rarity.COMMON, config.rarity(1, 0, true, 0.3), "and nothing rarer");
		assertEquals(Rarity.RARE, config.rarity(1, 0.5, false, 0.0474), "half the fatigue odds: Epic 0.0075, Rare 0.04");
	}

	@Test
	void itemRarityFollowsTheRankSum(@TempDir Path dir) throws IOException {
		RarityConfig config = ConfigLoader.load(dir).rarity();
		assertEquals(Rarity.COMMON, config.itemRarity(0));
		assertEquals(Rarity.UNCOMMON, config.itemRarity(1));
		assertEquals(Rarity.UNCOMMON, config.itemRarity(9));
		assertEquals(Rarity.RARE, config.itemRarity(10));
		assertEquals(Rarity.EPIC, config.itemRarity(20));
		assertEquals(Rarity.LEGENDARY, config.itemRarity(35));
	}
}
