package obujekuto.primordial.core.command;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import obujekuto.primordial.Primordial;

/** The /primordial root command. Later milestones add their subcommands here. */
public final class PrimordialCommand {
	private PrimordialCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		String version = FabricLoader.getInstance().getModContainer(Primordial.MOD_ID).orElseThrow()
				.getMetadata().getVersion().getFriendlyString();
		dispatcher.register(Commands.literal(Primordial.MOD_ID).executes(context -> {
			context.getSource().sendSuccess(() -> Component.literal("Primordial " + version), false);
			return 1;
		}));
	}
}
