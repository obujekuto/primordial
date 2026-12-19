package obujekuto.primordial.temperature;

/** The temperature formulas in °C, free of Minecraft so they can be unit tested. */
public final class TemperatureModel {
	/** Share of the gap to the felt temperature the body closes per second, before temperature_speed. */
	static final double BASE_RATE = 0.05;
	/** Vanilla base temperatures: snowy biomes, plains (comfortable), deserts. */
	private static final float SNOWY = 0.0f;
	private static final float PLAINS = 0.8f;
	private static final float DESERT = 2.0f;

	private TemperatureModel() {
	}

	/**
	 * A biome missing from the biome table, from vanilla's base temperature: linear through snowy biomes (env_snowy),
	 * plains (comfortable) and deserts (env_desert); colder biomes go up to half again past env_snowy, hotter ones
	 * stop at env_desert.
	 */
	public static double biome(float baseTemperature, TemperatureConfig config) {
		double comfortable = config.comfortable();
		if (baseTemperature < PLAINS) {
			double cold = comfortable + (config.envSnowy() - comfortable) * (PLAINS - baseTemperature) / (PLAINS - SNOWY);
			return Math.max(cold, comfortable + (config.envSnowy() - comfortable) * 1.5);
		}
		return Math.min(config.envDesert(), comfortable + (config.envDesert() - comfortable) * (baseTemperature - PLAINS) / (DESERT - PLAINS));
	}

	/**
	 * The temperature the player feels: the environment after what they wear. Each warm point keeps 1 °C of cold out,
	 * up to comfortable; above comfortable it traps {@code trapped} °C of heat instead. Each heat shield point keeps
	 * 1 °C of heat out, down to comfortable, and does nothing in the cold. Negative warmth (Drenched) makes it colder.
	 */
	public static double feelsLike(double environment, double warmth, double shield, double comfortable, double trapped) {
		if (environment < comfortable) {
			return Math.min(comfortable, environment + warmth);
		}
		return Math.max(comfortable, environment - shield) + trapped * warmth;
	}

	/** One second of the body moving toward the felt temperature. */
	public static double step(double body, double feelsLike, double speed) {
		return Math.clamp(body + (feelsLike - body) * BASE_RATE * speed, -100, 100);
	}
}
