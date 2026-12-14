package obujekuto.primordial.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AreaFatigueTest {
	static final int RADIUS = 32;
	static final long HOUR = 72_000;

	@Test
	void countsKillsWithinRadiusAndWindow() {
		AreaFatigue fatigue = new AreaFatigue();
		fatigue.add(0, 0, 0, RADIUS);
		fatigue.add(31, 0, 100, RADIUS);
		fatigue.add(-20, -20, 200, RADIUS);
		fatigue.add(40, 0, 300, RADIUS);
		assertEquals(3, fatigue.count(0, 0, 1000, RADIUS, HOUR), "the kill 40 blocks away is outside the radius");
		assertEquals(2, fatigue.count(0, 0, HOUR + 50, RADIUS, HOUR), "the first kill has expired");
		assertEquals(0, fatigue.count(5000, 5000, 1000, RADIUS, HOUR));
	}

	@Test
	void multiplierFallsToZero() {
		assertEquals(1, AreaFatigue.multiplier(0, 0.05));
		assertEquals(0.5, AreaFatigue.multiplier(10, 0.05), 1e-9);
		assertEquals(0, AreaFatigue.multiplier(25, 0.05));
	}
}
