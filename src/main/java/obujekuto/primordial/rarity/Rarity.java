package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import java.util.Locale;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * Rarity tiers shared by items and mobs, with vanilla's rarity colors. A mob's rarity decides how many modifiers
 * it rolls; an item's rarity follows how many enchantments it has.
 */
public enum Rarity implements StringRepresentable {
	COMMON(ChatFormatting.WHITE, 0, 0, 0),
	UNCOMMON(ChatFormatting.YELLOW, 1, 2, 1),
	RARE(ChatFormatting.AQUA, 3, 4, 4),
	EPIC(ChatFormatting.LIGHT_PURPLE, 5, 5, 7);

	public static final Codec<Rarity> CODEC = StringRepresentable.fromEnum(Rarity::values);

	private final ChatFormatting color;
	private final int minModifiers;
	private final int maxModifiers;
	private final int minEnchantments;

	Rarity(ChatFormatting color, int minModifiers, int maxModifiers, int minEnchantments) {
		this.color = color;
		this.minModifiers = minModifiers;
		this.maxModifiers = maxModifiers;
		this.minEnchantments = minEnchantments;
	}

	public ChatFormatting color() {
		return color;
	}

	/** How many modifiers this rarity rolls. */
	public int rollCount(RandomGenerator random) {
		return random.nextInt(minModifiers, maxModifiers + 1);
	}

	/** The rarity of a mob with this many modifiers. */
	public static Rarity forCount(int modifiers) {
		for (Rarity rarity : values()) {
			if (modifiers <= rarity.maxModifiers) {
				return rarity;
			}
		}
		return EPIC;
	}

	/** How many enchantments an item of this rarity gets, up to {@code maxEnchantments}. */
	public int enchantmentCount(int maxEnchantments, RandomGenerator random) {
		int max = this == EPIC ? maxEnchantments : values()[ordinal() + 1].minEnchantments - 1;
		return Math.min(maxEnchantments, random.nextInt(minEnchantments, Math.max(minEnchantments, max) + 1));
	}

	/** The rarity of an item with this many enchantments: Uncommon 1–3, Rare 4–6, Epic 7 and up. */
	public static Rarity forEnchantments(int enchantments) {
		Rarity result = COMMON;
		for (Rarity rarity : values()) {
			if (enchantments >= rarity.minEnchantments) {
				result = rarity;
			}
		}
		return result;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
