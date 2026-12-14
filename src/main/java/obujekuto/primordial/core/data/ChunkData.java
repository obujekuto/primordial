package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/** Zone the chunk belongs to and the season its biomes were last converted for. Empty until computed. */
public record ChunkData(Optional<Long> zone, Optional<Integer> seasonStamp) {
	public static final ChunkData DEFAULT = new ChunkData(Optional.empty(), Optional.empty());

	public static final Codec<ChunkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.optionalFieldOf("zone").forGetter(ChunkData::zone),
			Codec.INT.optionalFieldOf("season_stamp").forGetter(ChunkData::seasonStamp)
	).apply(instance, ChunkData::new));
}
