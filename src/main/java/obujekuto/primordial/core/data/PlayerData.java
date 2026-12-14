package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100. Wounded counts down while the player is online. {@code sidebar} is the player's
 * own choice to show or hide the sidebar; empty means the server default.
 */
public record PlayerData(double temperature, double wetness, int woundedTicks, List<Long> discoveredZones, Optional<Boolean> sidebar) {
	public static final PlayerData DEFAULT = new PlayerData(0, 0, 0, List.of(), Optional.empty());

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 0.0).forGetter(PlayerData::temperature),
			Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(PlayerData::wetness),
			Codec.INT.optionalFieldOf("wounded_ticks", 0).forGetter(PlayerData::woundedTicks),
			Codec.LONG.listOf().optionalFieldOf("discovered_zones", List.of()).forGetter(PlayerData::discoveredZones),
			Codec.BOOL.optionalFieldOf("sidebar").forGetter(PlayerData::sidebar)
	).apply(instance, PlayerData::new));

	public PlayerData withDiscovered(long zone) {
		List<Long> zones = new java.util.ArrayList<>(discoveredZones);
		zones.add(zone);
		return new PlayerData(temperature, wetness, woundedTicks, List.copyOf(zones), sidebar);
	}

	public PlayerData withWoundedTicks(int ticks) {
		return new PlayerData(temperature, wetness, ticks, discoveredZones, sidebar);
	}

	public PlayerData withTemperature(double body) {
		return new PlayerData(body, wetness, woundedTicks, discoveredZones, sidebar);
	}

	public PlayerData withWetness(double wet) {
		return new PlayerData(temperature, wet, woundedTicks, discoveredZones, sidebar);
	}

	public PlayerData withSidebar(boolean shown) {
		return new PlayerData(temperature, wetness, woundedTicks, discoveredZones, Optional.of(shown));
	}
}
