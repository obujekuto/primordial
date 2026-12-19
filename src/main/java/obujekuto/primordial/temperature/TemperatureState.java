package obujekuto.primordial.temperature;

import net.minecraft.ChatFormatting;

/** Body temperature bands in °C, coldest first, with the sidebar color: aqua when cold, red when hot. */
public enum TemperatureState {
	FREEZING("Freezing", ChatFormatting.AQUA),
	COLD("Cold", ChatFormatting.AQUA),
	COMFORTABLE("Comfortable", ChatFormatting.WHITE),
	WARM("Warm", ChatFormatting.WHITE),
	HOT("Hot", ChatFormatting.RED);

	private final String label;
	private final ChatFormatting color;

	TemperatureState(String label, ChatFormatting color) {
		this.label = label;
		this.color = color;
	}

	public String label() {
		return label;
	}

	public ChatFormatting color() {
		return color;
	}

	public static TemperatureState of(double body, TemperatureConfig config) {
		if (body <= config.freezingAt()) {
			return FREEZING;
		}
		if (body <= config.coldAt()) {
			return COLD;
		}
		if (body >= config.hotAt()) {
			return HOT;
		}
		return body >= config.warmAt() ? WARM : COMFORTABLE;
	}
}
