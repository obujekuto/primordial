package obujekuto.primordial.player;

import java.util.Optional;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.hud.Sidebar;

/**
 * Player level is the vanilla XP level: it sets max health, follows a flatter XP curve after
 * {@code xp_vanilla_until}, is kept on death (minus {@code death_levels_lost}), and death leaves the player
 * Wounded: half health and no natural regeneration for {@code wounded_minutes}.
 */
public final class PlayerLevels {
	private static final Identifier HEALTH_MODIFIER = Primordial.id("level_health");

	private PlayerLevels() {
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> updateMaxHealth(handler.player));
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				PlayerConfig config = PrimordialConfig.get().player();
				newPlayer.experienceLevel = Math.max(0, oldPlayer.experienceLevel - config.deathLevelsLost());
				newPlayer.experienceProgress = config.deathKeepProgress() ? oldPlayer.experienceProgress : 0;
				newPlayer.totalExperience = oldPlayer.totalExperience;
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			updateMaxHealth(newPlayer);
			int minutes = PrimordialConfig.get().player().woundedMinutes();
			if (!alive && minutes > 0) {
				newPlayer.setHealth(newPlayer.getMaxHealth() / 2);
				newPlayer.setAttached(PrimordialData.PLAYER, newPlayer.getAttachedOrCreate(PrimordialData.PLAYER).withWoundedTicks(minutes * 1200));
				obujekuto.primordial.advancement.Advancements.grant(newPlayer, "frontier/death");
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				updateMaxHealth(player);
				PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
				if (data.woundedTicks() > 0) {
					player.setAttached(PrimordialData.PLAYER, data.withWoundedTicks(Math.max(0, data.woundedTicks() - 20)));
				}
			}
		});
		Sidebar.addLine("wounded", Component.literal("Wounded"), player -> {
			int ticks = player.getAttachedOrCreate(PrimordialData.PLAYER).woundedTicks();
			int seconds = (ticks + 19) / 20;
			return ticks > 0
					? Optional.of(Component.literal(seconds / 60 + ":" + String.format("%02d", seconds % 60)).withStyle(ChatFormatting.RED))
					: Optional.empty();
		});
	}

	public static boolean isWounded(ServerPlayer player) {
		return player.getAttachedOrCreate(PrimordialData.PLAYER).woundedTicks() > 0;
	}

	private static void updateMaxHealth(ServerPlayer player) {
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		double bonus = maxHealth(player.experienceLevel, PrimordialConfig.get().player()) - maxHealth.getBaseValue();
		AttributeModifier current = maxHealth.getModifier(HEALTH_MODIFIER);
		if (current == null || current.amount() != bonus) {
			maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/** {@code min + (max − min) × (level − 1) / (maxLevel − 1)}, rounded to whole hearts. */
	static int maxHealth(int level, PlayerConfig config) {
		int clamped = Math.clamp(level, 1, config.maxLevel());
		double health = config.playerHealthMin()
				+ (config.playerHealthMax() - config.playerHealthMin()) * (clamped - 1) / (double) Math.max(1, config.maxLevel() - 1);
		return (int) Math.round(health / 2) * 2;
	}

	/**
	 * XP for the next level after {@code xp_vanilla_until}: {@code xp_per_level + xp_step × levels above it}.
	 * At max level no amount is enough, so the level stays capped.
	 */
	public static int xpNeeded(int level, PlayerConfig config) {
		if (level >= config.maxLevel()) {
			return Integer.MAX_VALUE;
		}
		return config.xpPerLevel() + config.xpStep() * (level + 1 - config.xpVanillaUntil());
	}
}
