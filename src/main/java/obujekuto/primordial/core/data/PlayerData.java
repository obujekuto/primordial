package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100. {@code sidebar} is the player's
 * own choice to show or hide the sidebar; empty means the server default. An {@code ironman} drops back to level 1
 * on death. {@code seen} holds the one-time tips the player has been shown.
 */
public record PlayerData(double temperature, double wetness, List<Long> discoveredZones, Optional<Boolean> sidebar, boolean ironman,
		List<String> seen) {
	public static final PlayerData DEFAULT = new PlayerData(0, 0, List.of(), Optional.empty(), false, List.of());

	public PlayerData(double temperature, double wetness, List<Long> discoveredZones, Optional<Boolean> sidebar, boolean ironman) {
		this(temperature, wetness, discoveredZones, sidebar, ironman, List.of());
	}

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 0.0).forGetter(PlayerData::temperature),
			Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(PlayerData::wetness),
			Codec.LONG.listOf().optionalFieldOf("discovered_zones", List.of()).forGetter(PlayerData::discoveredZones),
			Codec.BOOL.optionalFieldOf("sidebar").forGetter(PlayerData::sidebar),
			Codec.BOOL.optionalFieldOf("ironman", false).forGetter(PlayerData::ironman),
			Codec.STRING.listOf().optionalFieldOf("seen", List.of()).forGetter(PlayerData::seen)
	).apply(instance, PlayerData::new));

	public PlayerData withDiscovered(long zone) {
		List<Long> zones = new java.util.ArrayList<>(discoveredZones);
		zones.add(zone);
		return new PlayerData(temperature, wetness, List.copyOf(zones), sidebar, ironman, seen);
	}

	public PlayerData withTemperature(double body) {
		return new PlayerData(body, wetness, discoveredZones, sidebar, ironman, seen);
	}

	public PlayerData withWetness(double wet) {
		return new PlayerData(temperature, wet, discoveredZones, sidebar, ironman, seen);
	}

	public PlayerData withSidebar(boolean shown) {
		return new PlayerData(temperature, wetness, discoveredZones, Optional.of(shown), ironman, seen);
	}

	public PlayerData withIronman(boolean on) {
		return new PlayerData(temperature, wetness, discoveredZones, sidebar, on, seen);
	}

	public PlayerData withSeen(String tip) {
		List<String> tips = new java.util.ArrayList<>(seen);
		tips.add(tip);
		return new PlayerData(temperature, wetness, discoveredZones, sidebar, ironman, List.copyOf(tips));
	}
}
