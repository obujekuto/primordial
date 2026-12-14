package obujekuto.primordial.level;

import net.minecraft.ChatFormatting;
import obujekuto.primordial.core.config.PrimordialConfig;

/** How dangerous a mob level is for a player level, as the MMO-style colors of coredoc section 14. */
public enum LevelDifference {
	GRAY(ChatFormatting.GRAY),
	GREEN(ChatFormatting.GREEN),
	YELLOW(ChatFormatting.YELLOW),
	ORANGE(ChatFormatting.GOLD),
	RED(ChatFormatting.RED);

	private final ChatFormatting color;

	LevelDifference(ChatFormatting color) {
		this.color = color;
	}

	public ChatFormatting color() {
		return color;
	}

	public static LevelDifference of(int mobLevel, int playerLevel) {
		return of(mobLevel, playerLevel, PrimordialConfig.get().levels());
	}

	static LevelDifference of(int mobLevel, int playerLevel, LevelsConfig config) {
		int difference = mobLevel - playerLevel;
		int grayBelow = config.grayBase() + playerLevel / 10 * config.grayPer10();
		if (difference <= -grayBelow) {
			return GRAY;
		}
		if (difference < -config.fullXpBelow()) {
			return GREEN;
		}
		if (difference <= config.fullXpBelow()) {
			return YELLOW;
		}
		return difference * config.xpBonusPerLevel() >= config.xpBonusCap() - 1e-9 ? RED : ORANGE;
	}
}
