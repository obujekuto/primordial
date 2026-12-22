package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** A chunk's settled ticks at one moment, with the chunk's inhabited time and the level's game time then. */
public record Settling(long settled, long inhabited, long time) {
	public static final Codec<Settling> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.LONG.fieldOf("settled").forGetter(Settling::settled),
			Codec.LONG.fieldOf("inhabited").forGetter(Settling::inhabited),
			Codec.LONG.fieldOf("time").forGetter(Settling::time)
	).apply(instance, Settling::new));
}
