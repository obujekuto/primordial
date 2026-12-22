package obujekuto.primordial.temperature;

/**
 * Body temperature bands in °C, coldest first, with the sidebar color (players never see the names): blues when cold, darkest at Freezing; orange to
 * red when hot. Freezing and Overheating are where freeze damage and heat stroke start.
 */
public enum TemperatureState {
	FREEZING(0x3377EE),
	FRIGID(0x66AAFF),
	COLD(0xAADDFF),
	COMFORTABLE(0xFFFFFF),
	WARM(0xFFDD99),
	HOT(0xFF9944),
	OVERHEATING(0xFF4444);

	private final int color;

	TemperatureState(int color) {
		this.color = color;
	}

	public int color() {
		return color;
	}

	/** Frigid or Freezing: slower movement and mining. */
	public boolean frigid() {
		return compareTo(FRIGID) <= 0;
	}

	/** Hot or Overheating: slower movement and mining. */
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
