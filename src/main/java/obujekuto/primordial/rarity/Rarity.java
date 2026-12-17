package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import java.util.Locale;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * Rarity tiers shared by items and mobs, with vanilla's rarity colors and gold for Legendary. A mob's rarity decides
 * how many modifiers it rolls; an item's rarity follows the sum of its enchantment ranks ({@link RarityConfig#itemRarity}).
 */
public enum Rarity implements StringRepresentable {
	COMMON(ChatFormatting.WHITE, 0, 0),
	UNCOMMON(ChatFormatting.YELLOW, 1, 2),
	RARE(ChatFormatting.AQUA, 3, 4),
	EPIC(ChatFormatting.LIGHT_PURPLE, 5, 5),
	LEGENDARY(ChatFormatting.GOLD, 6, 6);

	public static final Codec<Rarity> CODEC = StringRepresentable.fromEnum(Rarity::values);

	private final ChatFormatting color;
	private final int minModifiers;
	private final int maxModifiers;

	Rarity(ChatFormatting color, int minModifiers, int maxModifiers) {
		this.color = color;
		this.minModifiers = minModifiers;
		this.maxModifiers = maxModifiers;
	}

	public ChatFormatting color() {
		return color;
	}

	/** How many modifiers this rarity rolls. */
	public int rollCount(RandomGenerator random) {
		return random.nextInt(minModifiers, maxModifiers + 1);
	}

	/** This rarity, or the one below that matches when the mob could only take {@code modifiers}. */
	public Rarity capped(int modifiers) {
		return modifiers >= minModifiers ? this : forCount(modifiers);
	}

	/** The rarity of a mob with this many modifiers. */
	public static Rarity forCount(int modifiers) {
		for (Rarity rarity : values()) {
			if (modifiers <= rarity.maxModifiers) {
				return rarity;
			}
		}
		return LEGENDARY;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
