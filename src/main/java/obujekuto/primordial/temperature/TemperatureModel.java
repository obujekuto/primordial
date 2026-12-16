package obujekuto.primordial.temperature;

/** The temperature formulas, free of Minecraft so they can be unit tested. Scale: −100 lethal cold to +100 lethal heat. */
public final class TemperatureModel {
	/** Share of the gap to the environment the body closes per second with no insulation, before temperature_speed. */
	static final double BASE_RATE = 0.05;
	/** Vanilla base temperatures: plains (comfortable), snowy biomes, deserts. */
	private static final float PLAINS = 0.8f;
	private static final float SNOWY = 0.0f;
	private static final float DESERT = 2.0f;

	private TemperatureModel() {
	}

	/**
	 * A biome's temperature from vanilla's base temperature, linear through plains (0), snowy biomes (env_snowy)
	 * and deserts (env_desert); colder biomes go up to half again past env_snowy, hotter ones stop at env_desert.
	 */
	public static double biome(float baseTemperature, TemperatureConfig config) {
		if (baseTemperature < PLAINS) {
			double cold = config.envSnowy() * (PLAINS - baseTemperature) / (PLAINS - SNOWY);
			return Math.max(cold, config.envSnowy() * 1.5);
		}
		return Math.min(config.envDesert(), config.envDesert() * (baseTemperature - PLAINS) / (DESERT - PLAINS));
	}

	/** {@code points / (points + K)}: more gear always helps, but never reaches 100%. */
	public static double insulation(int points, double k) {
		return points <= 0 ? 0 : points / (points + k);
	}

	/** One second of the body moving toward the environment. Insulation slows cooling, never heating. */
	public static double step(double body, double environment, double insulation, double speed) {
		double next = body + (environment - body) * BASE_RATE * speed * (environment < body ? 1 - insulation : 1);
		return Math.clamp(next, -100, 100);
	}
}
