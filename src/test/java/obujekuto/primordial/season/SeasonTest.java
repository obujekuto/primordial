package obujekuto.primordial.season;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SeasonTest {
	@Test
	void yearStartsInSpringAndLoops() {
		assertEquals(Season.SPRING, Season.of(0, 24));
		assertEquals(1, Season.dayOfSeason(0, 24));
		assertEquals(Season.SPRING, Season.of(23, 24));
		assertEquals(24, Season.dayOfSeason(23, 24));
		assertEquals(Season.SUMMER, Season.of(24, 24));
		assertEquals(Season.WINTER, Season.of(95, 24));
		assertEquals(Season.SPRING, Season.of(96, 24));
		assertEquals(3, Season.dayOfSeason(98, 24));
	}

	@Test
	void seasonalDayLengthKeepsTheDay() {
		for (Season season : Season.values()) {
			assertEquals(24000, 12000 / season.clockRate(true) + 12000 / season.clockRate(false), 1e-3, season.label());
		}
	}
}
