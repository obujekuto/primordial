package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** One modifier on an item or mob: its id from the modifier config and the value it rolled. */
public record ModifierRoll(String id, double value) {
	public static final Codec<ModifierRoll> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("id").forGetter(ModifierRoll::id),
			Codec.DOUBLE.fieldOf("value").forGetter(ModifierRoll::value)
	).apply(instance, ModifierRoll::new));
}
