package obujekuto.primordial.season;

import obujekuto.primordial.temperature.TemperatureConfig;

/** The four seasons in order; the year starts on day 1 of spring. Free of Minecraft so it can be unit tested. */
public enum Season {
	SPRING("Spring"),
	SUMMER("Summer"),
	AUTUMN("Autumn"),
	WINTER("Winter");

	private final String label;

	Season(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

	/** The season of a world day, counted from 0. */
	public static Season of(long day, int seasonDays) {
		return values()[(int) (day / seasonDays % 4)];
	}

	/** The day within its season, from 1 to season_days. */
	public static int dayOfSeason(long day, int seasonDays) {
		return (int) (day % seasonDays) + 1;
	}

	public Season previous() {
		return values()[(ordinal() + 3) % 4];
	}

	public double temperature(TemperatureConfig config) {
		return switch (this) {
			case SPRING, AUTUMN -> config.envSpringAutumn();
			case SUMMER -> config.envSummer();
			case WINTER -> config.envWinter();
		};
	}

	/** Spring and autumn shorten vanilla's clear spells between rains; summer and winter keep vanilla weather. */
	public double clearWeather(SeasonsConfig config) {
		return this == SPRING || this == AUTUMN ? config.springAutumnClearWeather() : 1;
	}

	/**
	 * Clock speed for seasonal day length: summer days and winter nights run at 3/4 speed, the other half of the
	 * day at 3/2, so a day still takes 24000 ticks and the moon keeps its phase.
	 */
	public float clockRate(boolean daytime) {
		return switch (this) {
			case SUMMER -> daytime ? 0.75f : 1.5f;
			case WINTER -> daytime ? 1.5f : 0.75f;
			default -> 1;
		};
	}
}
