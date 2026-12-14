package obujekuto.primordial.core.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.hud.Sidebar;
import net.minecraft.world.level.ChunkPos;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.level.zone.Zone;
import obujekuto.primordial.level.zone.Zones;

/** The /primordial root command. Later milestones add their subcommands here. */
public final class PrimordialCommand {
	private PrimordialCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		String version = FabricLoader.getInstance().getModContainer(Primordial.MOD_ID).orElseThrow()
				.getMetadata().getVersion().getFriendlyString();
		dispatcher.register(Commands.literal(Primordial.MOD_ID)
				.executes(context -> {
					context.getSource().sendSuccess(() -> Component.literal("Primordial " + version), false);
					return 1;
				})
				.then(Commands.literal("reload")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(PrimordialCommand::reload))
				.then(Commands.literal("config")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(PrimordialCommand::config))
				.then(Commands.literal("zone").executes(PrimordialCommand::zone))
				.then(Commands.literal("hud").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					Sidebar.setShown(player, !Sidebar.isShown(player));
					return 1;
				}))
				.then(DebugCommand.build()));
	}

	private static int reload(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		PrimordialConfig config;
		try {
			config = ConfigLoader.load(Primordial.configDir());
		} catch (IOException e) {
			Primordial.LOGGER.error("Config reload failed", e);
			source.sendFailure(Component.literal("Config reload failed, keeping the old config: " + e.getMessage()));
			return 0;
		}
		config.warnings().forEach(Primordial.LOGGER::warn);
		source.sendSuccess(() -> Component.literal("Config reloaded (" + config.preset().id() + ")"), true);
		sendWarnings(source, config);
		return 1;
	}

	private static int config(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		PrimordialConfig config = PrimordialConfig.get();
		source.sendSuccess(() -> Component.literal("Preset: " + config.preset().id()), false);
		for (var override : config.overrides()) {
			source.sendSuccess(() -> Component.literal(override.file() + "." + override.key() + " = " + override.value())
					.append(Component.literal(" (" + override.presetValue() + ")").withStyle(ChatFormatting.GRAY)), false);
		}
		sendWarnings(source, config);
		return 1;
	}

	private static int zone(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		BlockPos pos = BlockPos.containing(source.getPosition());
		ChunkPos chunk = ChunkPos.containing(pos);
		Optional<Zone> zone = Zones.zoneAt(source.getLevel(), chunk.x(), chunk.z());
		if (zone.isEmpty()) {
			context.getSource().sendFailure(Component.literal("This zone isn't worked out yet. Try again in a moment."));
			return 0;
		}
		int bonus = MobLevels.depthBonus(pos.getY());
		int maxLevel = PrimordialConfig.get().player().maxLevel();
		Identifier biome = Identifier.parse(zone.get().biome());
		context.getSource().sendSuccess(() -> Component.translatable(biome.toLanguageKey("biome"))
				.append(" \u00b7 Level " + Math.min(maxLevel, zone.get().minLevel() + bonus) + "\u2013" + Math.min(maxLevel, zone.get().maxLevel() + bonus)), false);
		return 1;
	}

	private static void sendWarnings(CommandSourceStack source, PrimordialConfig config) {
		for (String warning : config.warnings()) {
			source.sendSuccess(() -> Component.literal(warning).withStyle(ChatFormatting.YELLOW), false);
		}
	}
}
