package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100. {@code sidebar} is the player's own choice to show or hide the sidebar; empty means the
 * server default. {@code ironman}: the player opted in to Ironman.
 */
public record PlayerData(double temperature, double wetness, Optional<Boolean> sidebar, boolean ironman) {
	/** New players start at a comfortable 15 °C. */
	public static final PlayerData DEFAULT = new PlayerData(15, 0, Optional.empty(), false);

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 15.0).forGetter(PlayerData::temperature),
			Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(PlayerData::wetness),
			Codec.BOOL.optionalFieldOf("sidebar").forGetter(PlayerData::sidebar),
			Codec.BOOL.optionalFieldOf("ironman", false).forGetter(PlayerData::ironman)
	).apply(instance, PlayerData::new));

	public PlayerData withTemperature(double body) {
		return new PlayerData(body, wetness, sidebar, ironman);
	}

	public PlayerData withWetness(double wet) {
		return new PlayerData(temperature, wet, sidebar, ironman);
	}

	public PlayerData withSidebar(boolean shown) {
		return new PlayerData(temperature, wetness, Optional.of(shown), ironman);
	}

	public PlayerData withIronman(boolean on) {
		return new PlayerData(temperature, wetness, sidebar, on);
	}
}
