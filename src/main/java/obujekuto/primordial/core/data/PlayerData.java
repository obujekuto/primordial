package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100. {@code sidebar} is the player's
 * own choice to show or hide the sidebar; empty means the server default. An {@code ironman} drops back to level 0
 * on death.
 */
public record PlayerData(double temperature, double wetness, List<Long> discoveredZones, Optional<Boolean> sidebar, boolean ironman) {
	public static final PlayerData DEFAULT = new PlayerData(0, 0, List.of(), Optional.empty(), false);

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 0.0).forGetter(PlayerData::temperature),
			Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(PlayerData::wetness),
			Codec.LONG.listOf().optionalFieldOf("discovered_zones", List.of()).forGetter(PlayerData::discoveredZones),
			Codec.BOOL.optionalFieldOf("sidebar").forGetter(PlayerData::sidebar),
			Codec.BOOL.optionalFieldOf("ironman", false).forGetter(PlayerData::ironman)
	).apply(instance, PlayerData::new));

	public PlayerData withDiscovered(long zone) {
		List<Long> zones = new java.util.ArrayList<>(discoveredZones);
		zones.add(zone);
		return new PlayerData(temperature, wetness, List.copyOf(zones), sidebar, ironman);
	}

	public PlayerData withTemperature(double body) {
		return new PlayerData(body, wetness, discoveredZones, sidebar, ironman);
	}

	public PlayerData withWetness(double wet) {
		return new PlayerData(temperature, wet, discoveredZones, sidebar, ironman);
	}

	public PlayerData withSidebar(boolean shown) {
		return new PlayerData(temperature, wetness, discoveredZones, Optional.of(shown), ironman);
	}

	public PlayerData withIronman(boolean on) {
		return new PlayerData(temperature, wetness, discoveredZones, sidebar, on);
	}
}
