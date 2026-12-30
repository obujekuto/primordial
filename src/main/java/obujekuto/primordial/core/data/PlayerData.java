package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100 in whole points. {@code sidebar} is the player's own choice to show or hide the sidebar; empty means the
 * server default. {@code ironman}: the player opted in to Ironman;
 * {@code ironmanSince}: their play time, in ticks, when they last started a life as one.
 * {@code protection}: seconds left before temperature affects them; empty for a new player, who has the config's whole time left.
 */
public record PlayerData(double temperature, int wetness, Optional<Boolean> sidebar, boolean ironman, long ironmanSince,
		Optional<Integer> protection) {
	/** New players start at a comfortable 15 °C. */
	public static final PlayerData DEFAULT = new PlayerData(15, 0, Optional.empty(), false, 0, Optional.empty());

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 15.0).forGetter(PlayerData::temperature),
			Codec.INT.optionalFieldOf("wetness", 0).forGetter(PlayerData::wetness),
			Codec.BOOL.optionalFieldOf("sidebar").forGetter(PlayerData::sidebar),
			Codec.BOOL.optionalFieldOf("ironman", false).forGetter(PlayerData::ironman),
			Codec.LONG.optionalFieldOf("ironman_since", 0L).forGetter(PlayerData::ironmanSince),
			Codec.INT.optionalFieldOf("protection").forGetter(PlayerData::protection)
	).apply(instance, PlayerData::new));

	public PlayerData withTemperature(double body) {
		return new PlayerData(body, wetness, sidebar, ironman, ironmanSince, protection);
	}

	public PlayerData withWetness(int wet) {
		return new PlayerData(temperature, wet, sidebar, ironman, ironmanSince, protection);
	}

	public PlayerData withSidebar(boolean shown) {
		return new PlayerData(temperature, wetness, Optional.of(shown), ironman, ironmanSince, protection);
	}

	public PlayerData withIronman(boolean on, long since) {
		return new PlayerData(temperature, wetness, sidebar, on, since, protection);
	}

	public PlayerData withProtection(int seconds) {
		return new PlayerData(temperature, wetness, sidebar, ironman, ironmanSince, Optional.of(seconds));
	}
}
