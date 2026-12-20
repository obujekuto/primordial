package obujekuto.primordial.temperature;

/** The temperature formulas in °C, free of Minecraft so they can be unit tested. */
public final class TemperatureModel {
	/** Share of the gap to the felt temperature the body closes per second, before temperature_speed. */
	static final double BASE_RATE = 0.05;
	/** Insulation traps its full env_insulation_heat per point from this temperature up. */
	static final double FULL_HEAT_TRAP_AT = 40;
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
	 * The temperature the player feels: the environment after their insulation (points already weakened by wetness),
	 * then the wetness chill. In the cold each point keeps 1 °C out, up to comfortable. In the heat each point traps
	 * heat: nothing at warm_at, rising to env_insulation_heat per point at 40 °C. Negative points (Permeable) keep 1 °C
	 * of heat out each, down to comfortable.
	 */
	public static double feelsLike(double environment, double insulation, double chill, TemperatureConfig config) {
		double comfortable = config.comfortable();
		double felt;
		if (environment < comfortable) {
			felt = Math.min(comfortable, environment + Math.max(0, insulation));
		} else if (insulation < 0) {
			felt = Math.max(comfortable, environment + insulation);
		} else {
			double trap = Math.clamp((environment - config.warmAt()) / (FULL_HEAT_TRAP_AT - config.warmAt()), 0, 1);
			felt = environment + insulation * config.envInsulationHeat() * trap;
		}
		return felt + chill;
	}

	/**
	 * Wetness lost per second with nothing wetting the player: dry_natural, plus dry_warmth per 10 °C above 0, plus
	 * dry_heat_source scaled by the heat source's warmth over the strongest one's.
	 */
	public static double drying(double environment, double heatSource, double strongestHeatSource, TemperatureConfig config) {
		double heat = strongestHeatSource > 0 ? heatSource / strongestHeatSource : 0;
		return config.dryNatural() + config.dryHeatSource() * heat + config.dryWarmth() * Math.max(0, environment) / 10;
	}

	/** One second of the body moving toward the felt temperature. */
	public static double step(double body, double feelsLike, double speed) {
		return Math.clamp(body + (feelsLike - body) * BASE_RATE * speed, -100, 100);
	}
}
