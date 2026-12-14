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

	/**
	 * Kill XP multiplier: 0 for gray mobs, falling evenly from 1 to 0 across green, 1 for yellow below,
	 * and {@code xp_bonus_per_level} per level above the player up to {@code xp_bonus_cap}.
	 */
	public static double xpMultiplier(int mobLevel, int playerLevel, LevelsConfig config) {
		int difference = mobLevel - playerLevel;
		int grayBelow = grayBelow(playerLevel, config);
		if (difference <= -grayBelow) {
			return 0;
		}
		if (difference < -config.fullXpBelow()) {
			return (grayBelow + difference) / (double) (grayBelow - config.fullXpBelow());
		}
		return 1 + Math.min(config.xpBonusCap(), Math.max(0, difference) * config.xpBonusPerLevel());
	}

	private static int grayBelow(int playerLevel, LevelsConfig config) {
		return config.grayBase() + playerLevel / 10 * config.grayPer10();
	}

	static LevelDifference of(int mobLevel, int playerLevel, LevelsConfig config) {
		int difference = mobLevel - playerLevel;
		int grayBelow = grayBelow(playerLevel, config);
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
