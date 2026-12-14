package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * Primordial state of a player. Temperature runs from -100 (lethal cold) to 100 (lethal heat),
 * wetness from 0 to 100. Wounded counts down while the player is online.
 */
public record PlayerData(double temperature, double wetness, int woundedTicks, List<Long> discoveredZones) {
	public static final PlayerData DEFAULT = new PlayerData(0, 0, 0, List.of());

	public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.optionalFieldOf("temperature", 0.0).forGetter(PlayerData::temperature),
			Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(PlayerData::wetness),
			Codec.INT.optionalFieldOf("wounded_ticks", 0).forGetter(PlayerData::woundedTicks),
			Codec.LONG.listOf().optionalFieldOf("discovered_zones", List.of()).forGetter(PlayerData::discoveredZones)
	).apply(instance, PlayerData::new));
}
