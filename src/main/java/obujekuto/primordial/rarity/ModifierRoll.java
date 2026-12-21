package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * One modifier on a mob: its id from the modifier config, its rank (I–X) and the value of that rank when it was rolled.
 * Rank 0: rolled before modifiers had ranks.
 */
public record ModifierRoll(String id, double value, int rank) {
	public static final Codec<ModifierRoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("id").forGetter(ModifierRoll::id),
			Codec.DOUBLE.fieldOf("value").forGetter(ModifierRoll::value),
			Codec.INT.optionalFieldOf("rank", 0).forGetter(ModifierRoll::rank)
	).apply(instance, ModifierRoll::new));

	public ModifierRoll(String id, double value) {
		this(id, value, 0);
	}
}
