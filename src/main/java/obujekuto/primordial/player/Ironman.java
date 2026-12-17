package obujekuto.primordial.player;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Ironman: a player's own opt-in, at level 1 or below. They live with {@code ironman_health_mult} of their max health,
 * and when they die all their items are destroyed and all their XP is lost, none of either dropped. Their name is dark
 * red, and the server hears when they fall. Only an operator can turn it off.
 */
public final class Ironman {
	private static final String TEAM = "primordial_ironman";
	private static final long CONFIRM_TICKS = 30 * 20;
	private static final Identifier HEALTH_MODIFIER = Primordial.id("ironman_health");
	/** Game time a player first ran the command, waiting for the confirming second run. */
	private static final Map<UUID, Long> PENDING = new ConcurrentHashMap<>();

	private Ironman() {
	}

	public static boolean is(ServerPlayer player) {
		return player.getAttachedOrCreate(PrimordialData.PLAYER).ironman();
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> show(handler.player, is(handler.player)));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> show(newPlayer, is(newPlayer)));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player && is(player)) {
				player.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal(player.getGameProfile().name()
						+ " fell as an Ironman").withStyle(ChatFormatting.DARK_RED), false);
			}
		});
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			if (!alive && is(oldPlayer)) {
				newPlayer.experienceLevel = 0;
				newPlayer.experienceProgress = 0;
				newPlayer.totalExperience = 0;
			}
		});
	}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("ironman")
				.executes(Ironman::optIn)
				.then(Commands.literal("off").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.argument("player", EntityArgument.player()).executes(context -> {
							ServerPlayer player = EntityArgument.getPlayer(context, "player");
							set(player, false);
							context.getSource().sendSuccess(() -> Component.literal(player.getGameProfile().name() + " is no longer an Ironman"), true);
							return 1;
						})));
	}

	private static int optIn(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		if (is(player)) {
			context.getSource().sendFailure(Component.literal("You're already an Ironman"));
			return 0;
		}
		if (player.experienceLevel > 1) {
			context.getSource().sendFailure(Component.literal("Only players at level 1 or below can become an Ironman"));
			return 0;
		}
		long now = player.level().getGameTime();
		Long first = PENDING.remove(player.getUUID());
		if (first == null || now - first > CONFIRM_TICKS) {
			PENDING.put(player.getUUID(), now);
			context.getSource().sendSuccess(() -> Component.literal("You'll have half your health and lose all your items and XP when you die, and only an"
					+ " operator can undo this. Run /primordial ironman again to confirm."), false);
			return 1;
		}
		set(player, true);
		player.level().getServer().getPlayerList().broadcastSystemMessage(Component.literal(player.getGameProfile().name()
				+ " is now an Ironman").withStyle(ChatFormatting.DARK_RED), false);
		return 1;
	}

	private static void set(ServerPlayer player, boolean on) {
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withIronman(on));
		show(player, on);
	}

	/**
	 * The Ironman health cut, and a dark red name in the player list, chat and above the head through a vanilla team.
	 * The health cut is not saved with the player, so a changed multiplier applies at the next join.
	 */
	private static void show(ServerPlayer player, boolean on) {
		AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
		if (on) {
			maxHealth.addOrUpdateTransientModifier(new AttributeModifier(HEALTH_MODIFIER,
					PrimordialConfig.get().player().ironmanHealthMult() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			maxHealth.removeModifier(HEALTH_MODIFIER);
		}
		player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
		Scoreboard scoreboard = player.level().getServer().getScoreboard();
		PlayerTeam team = scoreboard.getPlayerTeam(TEAM);
		if (team == null) {
			team = scoreboard.addPlayerTeam(TEAM);
			team.setColor(java.util.Optional.of(net.minecraft.world.scores.TeamColor.DARK_RED));
		}
		String name = player.getScoreboardName();
		if (on) {
			scoreboard.addPlayerToTeam(name, team);
		} else if (team.getPlayers().contains(name)) {
			scoreboard.removePlayerFromTeam(name, team);
		}
	}
}
