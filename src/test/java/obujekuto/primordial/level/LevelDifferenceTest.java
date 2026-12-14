package obujekuto.primordial.level;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LevelDifferenceTest {
	@Test
	void matchesTheZonesSheetAtLevel40(@TempDir Path dir) throws IOException {
		LevelsConfig config = ConfigLoader.load(dir).levels();
		String expected = "RRGGYYYYYEEEEEEA";
		for (int i = 0; i < expected.length(); i++) {
			int mobLevel = 46 - i;
			LevelDifference color = switch (expected.charAt(i)) {
				case 'R' -> LevelDifference.RED;
				case 'G' -> LevelDifference.ORANGE;
				case 'Y' -> LevelDifference.YELLOW;
				case 'E' -> LevelDifference.GREEN;
				default -> LevelDifference.GRAY;
			};
			assertEquals(color, LevelDifference.of(mobLevel, 40, config), "mob level " + mobLevel);
		}
	}
}
