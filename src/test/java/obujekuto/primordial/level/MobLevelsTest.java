package obujekuto.primordial.level;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MobLevelsTest {
	@Test
	void overworldCurve() {
		assertEquals(1, MobLevels.curve(0, 0, 1, 20000, 80));
		assertEquals(1, MobLevels.curve(126, 0, 1, 20000, 80));
		assertEquals(2, MobLevels.curve(253, 0, 1, 20000, 80), "matches the Levels sheet: level 2 at 253 blocks");
		assertEquals(2, MobLevels.curve(0, -254, 1, 20000, 80));
		assertEquals(41, MobLevels.curve(6000, 8000, 1, 20000, 80), "halfway is level 40.5");
		assertEquals(80, MobLevels.curve(20000, 0, 1, 20000, 80));
		assertEquals(80, MobLevels.curve(-500000, 500000, 1, 20000, 80));
	}

	@Test
	void netherAndEndStartHigher() {
		assertEquals(40, MobLevels.curve(0, 0, 40, 2500, 80));
		assertEquals(60, MobLevels.curve(1250, 0, 40, 2500, 80));
		assertEquals(70, MobLevels.curve(0, 0, 70, 10000, 80), "Ender Dragon on the central island");
	}
}
