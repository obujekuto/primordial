package obujekuto.primordial.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZoneNamesTest {
	@Test
	void levelPicksTheWordEasiestFirst(@TempDir Path dir) throws IOException {
		ZoneNames names = ConfigLoader.load(dir).zoneNames();
		assertEquals("Lush", names.adjective("woodland", 1, 80));
		assertEquals("Lush", names.adjective("woodland", 8, 80));
		assertEquals("Sunny", names.adjective("woodland", 9, 80));
		assertEquals("Withered", names.adjective("woodland", 55, 80));
		assertEquals("Corrupted", names.adjective("woodland", 80, 80));
		assertEquals("", names.adjective("", 40, 80), "biomes without a category get no word");
	}

	@Test
	void serverFileReplacesWholeLists(@TempDir Path dir) throws IOException {
		Files.writeString(dir.resolve("zone_names.json"), """
				{"ocean": ["Still", "Wild"], "desert": ["Hot"], "cave": []}""");
		var config = ConfigLoader.load(dir);
		assertEquals("Still", config.zoneNames().adjective("ocean", 40, 80));
		assertEquals("Wild", config.zoneNames().adjective("ocean", 41, 80));
		assertEquals("Crystalline", config.zoneNames().adjective("cave", 1, 80));
		assertEquals(2, config.warnings().size(), config.warnings().toString());
	}
}
