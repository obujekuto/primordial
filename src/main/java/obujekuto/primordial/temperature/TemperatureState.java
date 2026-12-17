package obujekuto.primordial.temperature;

import net.minecraft.ChatFormatting;

/** Body temperature bands, coldest first, with the sidebar color: aqua when cold, gold when hot, dark red in heat stroke. */
public enum TemperatureState {
	FREEZING("Freezing", ChatFormatting.AQUA),
	COLD("Cold", ChatFormatting.AQUA),
	CHILLY("Chilly", ChatFormatting.WHITE),
	COMFORTABLE("Comfortable", ChatFormatting.WHITE),
	WARM("Warm", ChatFormatting.WHITE),
	HOT("Hot", ChatFormatting.GOLD),
	HEAT_STROKE("Heat stroke", ChatFormatting.DARK_RED);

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
		if (body <= config.chillyAt()) {
			return CHILLY;
		}
		if (body >= config.heatStrokeAt()) {
			return HEAT_STROKE;
		}
		if (body >= config.hotAt()) {
			return HOT;
		}
		return body >= config.warmAt() ? WARM : COMFORTABLE;
	}
}
