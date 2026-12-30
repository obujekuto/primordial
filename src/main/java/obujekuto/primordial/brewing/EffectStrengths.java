package obujekuto.primordial.brewing;

import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import obujekuto.primordial.Primordial;

/** The strengths of potions.json apply to the effects themselves, so beacons, golden apples, mobs and enchantments share them. */
public final class EffectStrengths {
	private static final Identifier HASTE = Primordial.id("haste");
	/** Vanilla's attribute modifiers whose amount comes from potions.json. */
	private static final Map<Identifier, PotionKind> SHARES = Map.of(
			Identifier.withDefaultNamespace("effect.speed"), PotionKind.SWIFTNESS,
			Identifier.withDefaultNamespace("effect.slowness"), PotionKind.SLOWNESS,
			Identifier.withDefaultNamespace("effect.strength"), PotionKind.STRENGTH,
			Identifier.withDefaultNamespace("effect.weakness"), PotionKind.WEAKNESS);
	/** Players can't be hurt more often than this, so stronger Poison deals more per hit instead. */
	private static final int SHORTEST_POISON_TICKS = 12;

	private EffectStrengths() {
	}

	public static void register() {
		MobEffects.HASTE.value().addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, HASTE, 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** An effect's attribute modifier at this amplifier. */
	public static AttributeModifier attribute(AttributeModifier vanilla, int amplifier) {
		PotionKind kind = SHARES.get(vanilla.id());
		if (kind != null) {
			double share = kind.config().strength(amplifier);
			return new AttributeModifier(vanilla.id(), kind == PotionKind.SLOWNESS || kind == PotionKind.WEAKNESS ? -Math.min(share, 1) : share,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}
		if (vanilla.id().equals(HASTE)) {
			// clients compute vanilla's 20% per level themselves
			return new AttributeModifier(HASTE, (1 + PotionKind.HASTE.config().strength(amplifier)) / (1 + 0.2 * (amplifier + 1)) - 1,
					AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		}
		return switch (vanilla.id().getPath()) {
			case "effect.haste" -> new AttributeModifier(vanilla.id(), 0, vanilla.operation());
			case "effect.absorption" -> new AttributeModifier(vanilla.id(), PotionKind.ABSORPTION.config().strength(amplifier), vanilla.operation());
			default -> vanilla;
		};
	}

	/** Ticks between two single points of Regeneration. */
	public static int regenerationTicks(int amplifier) {
		return Math.max(1, (int) Math.round(20 / PotionKind.REGENERATION.config().strength(amplifier)));
	}

	public static int poisonTicks(int amplifier) {
		return Math.max(SHORTEST_POISON_TICKS, (int) Math.round(20 / PotionKind.POISON.config().strength(amplifier)));
	}

	/** Damage of one hit of Poison, which never kills. */
	public static float poisonDamage(int amplifier, float health) {
		return Math.min((float) (PotionKind.POISON.config().strength(amplifier) * poisonTicks(amplifier) / 20), health - 1);
	}

	/** Ticks between two bites of lasting Saturation; a bite feeds its rank. */
	public static int saturationTicks(int amplifier) {
		return Math.max(1, (int) Math.round(1200 * (amplifier + 1) / PotionKind.SATURATION.config().strength(amplifier)));
	}

	/** The amplifier closest to vanilla's level I: its flat Strength and Weakness are nearest our rank III. */
	public static int likeVanilla(Holder<MobEffect> effect) {
		return effect.is(MobEffects.STRENGTH) || effect.is(MobEffects.WEAKNESS) ? 2 : 0;
	}
}
