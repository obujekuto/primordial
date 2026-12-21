package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import java.util.Locale;
import java.util.random.RandomGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/**
 * Rarity tiers shared by items and mobs, colored like vanilla's: Common §f #FFFFFF, Uncommon §e #FFFF55, Rare §b #55FFFF,
 * Epic §d #FF55FF, and our own Legendary in orange §6 #FFAA00. A mob's rarity decides
 * how many modifiers it rolls; an item's rarity follows the sum of its enchantment ranks ({@link RarityConfig#itemRarity}).
 */
public enum Rarity implements StringRepresentable {
	COMMON(ChatFormatting.WHITE, 0xFFFFFF, 0, 0),
	UNCOMMON(ChatFormatting.YELLOW, 0xFFFF55, 1, 2),
	RARE(ChatFormatting.AQUA, 0x55FFFF, 3, 4),
	EPIC(ChatFormatting.LIGHT_PURPLE, 0xFF55FF, 5, 5),
	LEGENDARY(ChatFormatting.GOLD, 0xFFAA00, 6, 6);

	public static final Codec<Rarity> CODEC = StringRepresentable.fromEnum(Rarity::values);

	private final ChatFormatting color;
	private final int rgb;
	private final int minModifiers;
	private final int maxModifiers;

	Rarity(ChatFormatting color, int rgb, int minModifiers, int maxModifiers) {
		this.color = color;
		this.rgb = rgb;
		this.minModifiers = minModifiers;
		this.maxModifiers = maxModifiers;
	}

	public ChatFormatting color() {
		return color;
	}

	/** {@link #color} as 0xRRGGBB, for particles. */
	public int rgb() {
		return rgb;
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
