package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/** Level, rarity and modifiers rolled once when a mob spawns. A mob without this data hasn't been rolled yet. */
public record MobData(int level, Rarity rarity, List<ModifierRoll> modifiers) {
	public static final Codec<MobData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(MobData::level),
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(MobData::rarity),
			ModifierRoll.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(MobData::modifiers)
	).apply(instance, MobData::new));
}
