package obujekuto.primordial.temperature;

/** Wetness bands, driest first. Each multiplies insulation; Drenched turns it negative. */
public enum WetnessState {
	DRY("Dry"),
	DAMP("Damp"),
	WET("Wet"),
	SOAKED("Soaked"),
	DRENCHED("Drenched");

	private final String label;

	WetnessState(String label) {
		this.label = label;
	}

	public String label() {
		return label;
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
}
