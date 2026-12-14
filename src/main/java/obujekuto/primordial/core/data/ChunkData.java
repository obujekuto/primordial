package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * The season the chunk's biomes were last converted for; empty until the first conversion.
 * Zones aren't stored here: they also cover chunks not generated yet, so they live in the zone cache.
 */
public record ChunkData(Optional<Integer> seasonStamp) {
	public static final ChunkData DEFAULT = new ChunkData(Optional.empty());

	public static final Codec<ChunkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("season_stamp").forGetter(ChunkData::seasonStamp)
	).apply(instance, ChunkData::new));
}
