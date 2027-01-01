package obujekuto.primordial.core.command;

import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionProviders;
import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.IntFunction;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.loot.DiamondNuggets;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRolls;

/** The /primordial root command and its subcommands. */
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
				.then(Commands.literal("enchantment").then(Commands.argument("enchantment", StringArgument.word())
						.suggests(SuggestionProviders.serverOnly((server, context, builder) -> {
							var config = PrimordialConfig.get();
							java.util.stream.Stream.concat(config.itemModifiers().keySet().stream(), config.vanillaEnchants().keySet().stream()).distinct().sorted()
									.filter(id -> id.startsWith(builder.getRemainingLowerCase())).forEach(builder::suggest);
							return builder.buildFuture();
						}))
						.executes(PrimordialCommand::modifier)))
				.then(Commands.literal("hud").executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					Sidebar.setShown(player, !Sidebar.isShown(player));
					return 1;
				}))
				.then(obujekuto.primordial.player.Ironman.command())
				.then(give())
				.then(InspectCommand.build())
				.then(Commands.literal("time").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(length("daylength", "Day", "day_minutes", () -> PrimordialConfig.get().world().dayMinutes()))
						.then(length("nightlength", "Night", "night_minutes", () -> PrimordialConfig.get().world().nightMinutes()))
						.then(Commands.literal("rate")
								.executes(c -> {
									float rate = obujekuto.primordial.season.Seasons.rateMultiplier();
									c.getSource().sendSuccess(() -> Component.literal("Time rate ×" + rate), false);
									return 1;
								})
								.then(Commands.argument("multiplier", net.minecraft.commands.arguments.FloatArgument.floatArg(0.01f, 100f)).executes(c -> {
									float rate = net.minecraft.commands.arguments.FloatArgument.getFloat(c, "multiplier");
									obujekuto.primordial.season.Seasons.setRateMultiplier(c.getSource().getServer(), rate);
									c.getSource().sendSuccess(() -> Component.literal("Time rate ×" + rate), true);
									return 1;
								}))))
				.then(DebugCommand.build()));
	}

	/** {@code time daylength|nightlength [<minutes>]}: shows it, or saves it to world.json; the clock follows within a second. */
	private static LiteralArgumentBuilder<CommandSourceStack> length(String literal, String name, String key, DoubleSupplier minutes) {
		Command<CommandSourceStack> show = c -> {
			c.getSource().sendSuccess(() -> Component.literal(name + " length: " + new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT))
					.format(minutes.getAsDouble()) + " minutes"), false);
			return 1;
		};
		return Commands.literal(literal).executes(show)
				.then(Commands.argument("minutes", IntegerArgument.integer(1, 1440)).executes(c -> {
					try {
						ConfigLoader.change(Primordial.configDir(), "world", key, new JsonPrimitive(IntegerArgument.getInteger(c, "minutes")));
					} catch (IOException e) {
						c.getSource().sendFailure(Component.literal("Can't save it: " + e.getMessage()));
						return 0;
					}
					return show.run(c);
				}));
	}

	/** What a modifier does, and its value at each rank. */
	private static int modifier(CommandContext<CommandSourceStack> context) {
		var config = PrimordialConfig.get();
		String id = StringArgument.getString(context, "enchantment");
		ModifierDefinition modifier = config.itemModifiers().getOrDefault(id, config.vanillaEnchants().get(id));
		if (modifier == null) {
			context.getSource().sendFailure(Component.literal("No such enchantment"));
			return 0;
		}
		int maxRank = config.enchanting().maxRank();
		context.getSource().sendSuccess(() -> Component.literal(modifier.name()).withStyle(ChatFormatting.YELLOW)
				.append(Component.literal(" " + modifier.description()).withStyle(ChatFormatting.GRAY)), false);
		for (int rank = 1; rank <= modifier.ranks(maxRank); rank++) {
			int shown = rank;
			context.getSource().sendSuccess(() -> Component.translatable("enchantment.level." + shown).append(" ")
					.append(ModifierRolls.format(modifier.value(shown, maxRank), modifier.unit())), false);
		}
		return 1;
	}

	/** {@code give <players> <item> [<count>]}: Diamond Nuggets, which /give can't make. */
	private static LiteralArgumentBuilder<CommandSourceStack> give() {
		Map<String, IntFunction<ItemStack>> items = new LinkedHashMap<>();
		items.put("diamond_nugget", DiamondNuggets::nugget);
		LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal("give").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
		RequiredArgumentBuilder<CommandSourceStack, ?> players = Commands.argument("players", EntityArgument.players());
		items.forEach((id, make) -> players.then(Commands.literal(id)
				.executes(c -> give(c, make, 1))
				.then(Commands.argument("count", IntegerArgument.integer(1, 6400)).executes(c -> give(c, make, IntegerArgument.getInteger(c, "count"))))));
		return give.then(players);
	}

	private static int give(CommandContext<CommandSourceStack> c, IntFunction<ItemStack> make, int count) throws CommandSyntaxException {
		Collection<ServerPlayer> targets = EntityArgument.getPlayers(c, "players");
		for (ServerPlayer player : targets) {
			for (int left = count; left > 0; ) {
				ItemStack stack = make.apply(1);
				int size = Math.min(left, stack.getMaxStackSize());
				stack.setCount(size);
				left -= size;
				if (!player.getInventory().add(stack)) {
					player.spawnAtLocation(player.level(), stack);
				}
			}
		}
		ItemStack shown = make.apply(count);
		c.getSource().sendSuccess(() -> Component.literal("Gave " + count + " ").append(shown.getHoverName())
				.append(" to " + (targets.size() == 1 ? targets.iterator().next().getName().getString() : targets.size() + " players")), true);
		return targets.size();
	}

	private static int reload(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		PrimordialConfig before = PrimordialConfig.get();
		PrimordialConfig config;
		try {
			config = ConfigLoader.load(Primordial.configDir());
		} catch (IOException e) {
			Primordial.LOGGER.error("Config reload failed", e);
			source.sendFailure(Component.literal("Config reload failed, keeping the old config: " + e.getMessage()));
			return 0;
		}
		config.warnings().forEach(Primordial.LOGGER::warn);
		source.sendSuccess(() -> Component.literal("Config reloaded"), true);
		// food tooltips show values from the config
		source.getServer().getPlayerList().getPlayers().forEach(player -> player.containerMenu.sendAllDataToRemote());
		// enchantments, item components, spawns and terrain are built once at server start
		List<String> restart = new ArrayList<>();
		if (before.world().betaTerrain() != config.world().betaTerrain()) {
			restart.add("world.beta_terrain");
		}
		if (before.world().phantomSpawnWeight() != config.world().phantomSpawnWeight()) {
			restart.add("world.phantom_spawn_weight");
		}
		if (!before.enchantability().equals(config.enchantability())) {
			restart.add("enchantability");
		}
		if (before.enchanting().maxRank() != config.enchanting().maxRank()) {
			restart.add("enchanting.max_rank");
		} else {
			config.itemModifiers().forEach((id, modifier) -> {
				ModifierDefinition old = before.itemModifiers().get(id);
				int maxRank = config.enchanting().maxRank();
				if (old == null || old.weight() != modifier.weight() || old.ranks(maxRank) != modifier.ranks(maxRank) || !old.rollsOn().equals(modifier.rollsOn())) {
					restart.add("item_modifiers." + id);
				}
			});
			// the copies of vanilla enchantments get their weight, ranked effects and wolf armor slot at start-up
			config.vanillaEnchants().forEach((id, copy) -> {
				ModifierDefinition old = before.vanillaEnchants().get(id);
				if (old == null || old.weight() != copy.weight() || old.min() != copy.min() || old.max() != copy.max()
						|| old.rollsOn().contains("wolf_armor") != copy.rollsOn().contains("wolf_armor")) {
					restart.add("vanilla_enchants." + id);
				}
			});
		}
		if (!restart.isEmpty()) {
			source.sendSuccess(() -> Component.literal("Restart to apply: " + String.join(", ", restart)).withStyle(ChatFormatting.YELLOW), false);
		}
		sendWarnings(source, config);
		return 1;
	}

	private static int config(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		PrimordialConfig config = PrimordialConfig.get();
		if (config.overrides().isEmpty()) {
			source.sendSuccess(() -> Component.literal("All values are the defaults"), false);
		}
		for (var override : config.overrides()) {
			source.sendSuccess(() -> Component.literal(override.file() + "." + override.key() + " = " + override.value())
					.append(Component.literal(" (" + override.defaultValue() + ")").withStyle(ChatFormatting.GRAY)), false);
		}
		sendWarnings(source, config);
		return 1;
	}

	private static void sendWarnings(CommandSourceStack source, PrimordialConfig config) {
		for (String warning : config.warnings()) {
			source.sendSuccess(() -> Component.literal(warning).withStyle(ChatFormatting.YELLOW), false);
		}
	}
}
