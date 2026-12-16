package obujekuto.primordial.rarity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RarityChanceTest {
	@Test
	void chancesRiseWithLevel(@TempDir Path dir) throws IOException {
		RarityConfig config = ConfigLoader.load(dir).rarity();
		assertEquals(Rarity.UNCOMMON, config.rarity(1, 80, 0.049));
		assertEquals(Rarity.COMMON, config.rarity(1, 80, 0.051), "no rare or epic at level 1");
		assertEquals(Rarity.EPIC, config.rarity(80, 80, 0.019));
		assertEquals(Rarity.RARE, config.rarity(80, 80, 0.119));
		assertEquals(Rarity.UNCOMMON, config.rarity(80, 80, 0.419));
		assertEquals(Rarity.COMMON, config.rarity(80, 80, 0.421));
		assertEquals(Rarity.UNCOMMON, config.rarity(19, 80, 0.0), "no Rare below level 20");
		assertEquals(Rarity.RARE, config.rarity(39, 80, 0.0), "no Epic below level 40");
	}
}
