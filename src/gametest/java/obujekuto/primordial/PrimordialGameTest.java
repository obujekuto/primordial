package obujekuto.primordial;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

public class PrimordialGameTest {
	@GameTest
	public void rootCommandPrintsVersion(GameTestHelper helper) {
		List<String> messages = run(helper, "primordial");
		helper.assertTrue(messages.size() == 1 && messages.getFirst().startsWith("Primordial "),
				Component.literal("/primordial output: " + messages));
		helper.succeed();
	}

	@GameTest
	public void configCommandsWork(GameTestHelper helper) {
		List<String> reload = run(helper, "primordial reload");
		helper.assertTrue(reload.equals(List.of("Config reloaded (standard)")),
				Component.literal("/primordial reload output: " + reload));
		List<String> config = run(helper, "primordial config");
		helper.assertTrue(config.equals(List.of("Preset: standard")),
				Component.literal("/primordial config output: " + config));
		helper.succeed();
	}

	/** Runs a command as the server console and returns the chat lines it sent back. */
	static List<String> run(GameTestHelper helper, String command) {
		List<String> messages = new ArrayList<>();
		CommandSource capture = new CommandSource() {
			@Override
			public void sendSystemMessage(Component message) {
				messages.add(message.getString());
			}

			@Override
			public boolean acceptsSuccess() {
				return true;
			}

			@Override
			public boolean acceptsFailure() {
				return true;
			}

			@Override
			public boolean shouldInformAdmins() {
				return false;
			}
		};
		var server = helper.getLevel().getServer();
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(capture), command);
		return messages;
	}
}
