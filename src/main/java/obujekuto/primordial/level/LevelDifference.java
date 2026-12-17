package obujekuto.primordial.level;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;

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

	/**
	 * The level gap between a player and a mob above their level: the mob deals {@code level_gap_per_level} more damage
	 * to the player per level of difference and takes as much less from them, up to {@code level_gap_max}.
	 */
	public static float gap(float amount, LivingEntity victim, DamageSource source) {
		LevelsConfig config = PrimordialConfig.get().levels();
		if (victim instanceof Player player && source.getEntity() instanceof Mob mob && mob.getAttached(PrimordialData.MOB) instanceof MobData data) {
			return (float) (amount * (1 + share(data.level() - player.experienceLevel, config)));
		}
		if (source.getEntity() instanceof Player player && victim.getAttached(PrimordialData.MOB) instanceof MobData data) {
			return (float) (amount * (1 - share(data.level() - player.experienceLevel, config)));
		}
		return amount;
	}

	private static double share(int levelsAbove, LevelsConfig config) {
		return Math.min(config.levelGapMax(), Math.max(0, levelsAbove) * config.levelGapPerLevel());
	}

	/** A new player's level 0 counts as 1, so level 1 mobs don't look dangerous to them. */
	public static LevelDifference of(int mobLevel, int playerLevel) {
		return of(mobLevel, Math.max(1, playerLevel), PrimordialConfig.get().levels());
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
