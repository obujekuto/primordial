package obujekuto.primordial.temperature;

/**
 * Wetness bands, driest first, with the sidebar color: white when Dry, a darker blue the wetter. Each multiplies
 * insulation and changes the felt temperature (a chill).
 */
public enum WetnessState {
	DRY("Dry", 0xFFFFFF),
	DAMP("Damp", 0xAADDFF),
	WET("Wet", 0x66AAFF),
	SOAKED("Soaked", 0x3377EE),
	DRENCHED("Drenched", 0x1F4FCC);

	private final String label;
	private final int color;

	WetnessState(String label, int color) {
		this.label = label;
		this.color = color;
	}

	public String label() {
		return label;
	}

	public int color() {
		return color;
	}

	public static WetnessState of(double wetness, TemperatureConfig config) {
		if (wetness >= config.drenchedAt()) {
			return DRENCHED;
		}
		if (wetness >= config.soakedAt()) {
			return SOAKED;
		}
		if (wetness >= config.wetAt()) {
			return WET;
		}
		return wetness >= config.dampAt() ? DAMP : DRY;
	}

	public double insulationMultiplier(TemperatureConfig config) {
		return switch (this) {
			case DRY -> 1;
			case DAMP -> config.dampInsulation();
			case WET -> config.wetInsulation();
			case SOAKED -> config.soakedInsulation();
			case DRENCHED -> config.drenchedInsulation();
		};
	}

	/** °C the wetness adds to the felt temperature: 0 when Dry, colder the wetter. */
	public double chill(TemperatureConfig config) {
		return switch (this) {
			case DRY -> 0;
			case DAMP -> config.dampChill();
			case WET -> config.wetChill();
			case SOAKED -> config.soakedChill();
			case DRENCHED -> config.drenchedChill();
		};
	}
}
