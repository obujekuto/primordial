package obujekuto.primordial.player;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.level.LevelDifference;
import obujekuto.primordial.level.LevelsConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerLevelsTest {
	static PlayerConfig player;
	static LevelsConfig levels;

	@BeforeAll
	static void load(@TempDir Path dir) throws IOException {
		var config = ConfigLoader.load(dir);
		player = config.player();
		levels = config.levels();
	}

	@Test
	void maxHealthMatchesTheLevelsSheet() {
		int[][] sheet = {{0, 10}, {1, 10}, {2, 10}, {5, 12}, {10, 14}, {15, 16}, {20, 18}, {25, 20}, {30, 22}, {40, 24},
				{50, 28}, {60, 32}, {70, 36}, {80, 40}, {95, 40}};
		for (int[] row : sheet) {
			assertEquals(row[1], PlayerLevels.maxHealth(row[0], player), "level " + row[0]);
		}
	}

	@Test
	void xpCurveAfterLevel30() {
		assertEquals(124, PlayerLevels.xpNeeded(30, player));
		assertEquals(320, PlayerLevels.xpNeeded(79, player), "coredoc: a level costs 320 at 80");
		assertEquals(Integer.MAX_VALUE, PlayerLevels.xpNeeded(80, player), "capped at max level");
		int total = 1395;
		for (int level = 30; level < 80; level++) {
			total += PlayerLevels.xpNeeded(level, player);
		}
		assertEquals(12495, total, "total XP to level 80 from the Levels sheet");
	}

	@Test
	void killXpByLevelDifferenceMatchesTheZonesSheet() {
		double[][] sheet = {{46, 1.25}, {45, 1.25}, {44, 1.2}, {43, 1.15}, {42, 1.1}, {41, 1.05}, {40, 1}, {38, 1},
				{37, 6 / 7.0}, {32, 1 / 7.0}, {31, 0}, {20, 0}};
		for (double[] row : sheet) {
			assertEquals(row[1], LevelDifference.xpMultiplier((int) row[0], 40, levels), 1e-9, "mob level " + row[0]);
		}
	}
}
