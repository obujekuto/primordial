package obujekuto.primordial.temperature;

/**
 * Body temperature bands in °C, coldest first, with the sidebar color: blues when cold, darkest at Freezing; orange to
 * red when hot. Freezing and Overheating are where freeze damage and heat stroke start.
 */
public enum TemperatureState {
	FREEZING("Freezing", 0x3377EE),
	FRIGID("Frigid", 0x66AAFF),
	COLD("Cold", 0xAADDFF),
	COMFORTABLE("Comfortable", 0xFFFFFF),
	WARM("Warm", 0xFFDD99),
	HOT("Hot", 0xFF9944),
	OVERHEATING("Overheating", 0xFF4444);

	private final String label;
	private final int color;

	TemperatureState(String label, int color) {
		this.label = label;
		this.color = color;
	}

	public String label() {
		return label;
	}

	public int color() {
		return color;
	}

	/** Frigid or Freezing: slower movement and mining. */
	public boolean frigid() {
		return compareTo(FRIGID) <= 0;
	}

	/** Hot or Overheating: slower attacks. */
	public boolean hot() {
		return compareTo(HOT) >= 0;
	}

	public static TemperatureState of(double body, TemperatureConfig config) {
		if (body <= config.freezingDamageAt()) {
			return FREEZING;
		}
		if (body <= config.freezingAt()) {
			return FRIGID;
		}
		if (body <= config.coldAt()) {
			return COLD;
		}
		if (body >= config.heatStrokeAt()) {
			return OVERHEATING;
		}
		if (body >= config.hotAt()) {
			return HOT;
		}
		return body >= config.warmAt() ? WARM : COMFORTABLE;
	}
}
