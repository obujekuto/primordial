package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/**
 * Level, rarity and modifiers rolled once when a mob spawns. A mob without this data hasn't been rolled yet.
 * {@code summoned}: a Summoner mob has already called its copies. {@code experience}: a pet's XP toward its next level.
 */
public record MobData(int level, Rarity rarity, List<ModifierRoll> modifiers, boolean summoned, int experience) {
	public static final Codec<MobData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(MobData::level),
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(MobData::rarity),
			ModifierRoll.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(MobData::modifiers),
			Codec.BOOL.optionalFieldOf("summoned", false).forGetter(MobData::summoned),
			Codec.INT.optionalFieldOf("experience", 0).forGetter(MobData::experience)
	).apply(instance, MobData::new));

	public MobData(int level, Rarity rarity, List<ModifierRoll> modifiers) {
		this(level, rarity, modifiers, false, 0);
	}

	/** Item level of the mob's drops: its level, +1 when Rare, +2 when Epic. */
	public int dropLevel() {
		return level + switch (rarity) {
			case RARE -> 1;
			case EPIC -> 2;
			default -> 0;
		};
	}

	public MobData withSummoned() {
		return new MobData(level, rarity, modifiers, true, experience);
	}

	public MobData withLevel(int newLevel, int newExperience) {
		return new MobData(newLevel, rarity, modifiers, summoned, newExperience);
	}
}
