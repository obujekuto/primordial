package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/**
 * Rarity and modifiers rolled once when a mob spawns. A mob without this data hasn't been rolled yet.
 * {@code summoned}: a Summoner mob has already called its copies.
 * {@code spawn}: where it was rolled; area fatigue counts its kill there, so luring mobs to a kill spot doesn't spread it.
 */
public record MobData(Rarity rarity, List<ModifierRoll> modifiers, boolean summoned, Optional<BlockPos> spawn) {
	public static final MobData COMMON = new MobData(Rarity.COMMON, List.of());

	public static final Codec<MobData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(MobData::rarity),
			ModifierRoll.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(MobData::modifiers),
			Codec.BOOL.optionalFieldOf("summoned", false).forGetter(MobData::summoned),
			BlockPos.CODEC.optionalFieldOf("spawn").forGetter(MobData::spawn)
	).apply(instance, MobData::new));

	public MobData(Rarity rarity, List<ModifierRoll> modifiers) {
		this(rarity, modifiers, false, Optional.empty());
	}

	public MobData withSummoned() {
		return new MobData(rarity, modifiers, true, spawn);
	}

	public MobData withSpawn(BlockPos pos) {
		return new MobData(rarity, modifiers, summoned, Optional.of(pos));
	}
}
