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

	@Test
	void springAndAutumnRainMoreOften() {
		SeasonsConfig config = new SeasonsConfig(24, 0, 1.5, 0.5, 0.25, 0.5, 0.5, 0.25, 1, 0.5, 10, false);
		assertEquals(0.5, Season.SPRING.clearWeather(config));
		assertEquals(0.5, Season.AUTUMN.clearWeather(config));
		assertEquals(1, Season.SUMMER.clearWeather(config));
		assertEquals(1, Season.WINTER.clearWeather(config));
	}
}
