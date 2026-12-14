package obujekuto.primordial.rarity;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

/** Rarity tiers shared by items and mobs, with vanilla's rarity colors. */
public enum Rarity implements StringRepresentable {
	COMMON(ChatFormatting.WHITE),
	UNCOMMON(ChatFormatting.YELLOW),
	RARE(ChatFormatting.AQUA),
	EPIC(ChatFormatting.LIGHT_PURPLE);

	public static final Codec<Rarity> CODEC = StringRepresentable.fromEnum(Rarity::values);

	private final ChatFormatting color;

	Rarity(ChatFormatting color) {
		this.color = color;
	}

	public ChatFormatting color() {
		return color;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
