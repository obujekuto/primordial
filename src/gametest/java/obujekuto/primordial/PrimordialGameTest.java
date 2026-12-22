package obujekuto.primordial;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.commands.CommandSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

public class PrimordialGameTest {
	/** Loads every mixin target now, so a mixin on a class the other tests never touch still fails the build. */
	@GameTest
	public void everyMixinApplies(GameTestHelper helper) {
		org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		helper.succeed();
	}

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
		helper.assertTrue(reload.equals(List.of("Config reloaded")),
				Component.literal("/primordial reload output: " + reload));
		List<String> config = run(helper, "primordial config");
		helper.assertTrue(config.equals(List.of("All values are the defaults")),
				Component.literal("/primordial config output: " + config));
		helper.succeed();
	}

	@GameTest
	public void debugCommandSetsChunkData(GameTestHelper helper) {
		var pos = helper.absolutePos(BlockPos.ZERO);
		String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
		List<String> set = run(helper, "primordial debug chunk " + at + " set {season_stamp: 7}");
		helper.assertTrue(set.size() == 1 && set.getFirst().endsWith("{season_stamp: 7}"), Component.literal("debug set output: " + set));
		List<String> bad = run(helper, "primordial debug chunk " + at + " set {season_stamp: \"x\"}");
		helper.assertTrue(bad.size() == 1 && bad.getFirst().startsWith("Invalid data"), Component.literal("debug bad set output: " + bad));
		helper.succeed();
	}

	@GameTest
	public void timeRateMultipliesTheClock(GameTestHelper helper) {
		List<String> set = run(helper, "primordial time rate 0.5");
		helper.assertTrue(set.equals(List.of("Time rate ×0.5")), Component.literal("/primordial time rate output: " + set));
		helper.assertValueEqual(obujekuto.primordial.season.Seasons.rateMultiplier(), 0.5f, Component.literal("multiplier"));
		run(helper, "primordial time rate 1");
		helper.succeed();
	}

	@GameTest
	public void dayAndNightLengthAreSaved(GameTestHelper helper) throws java.io.IOException {
		var file = Primordial.configDir().resolve("world.json");
		String before = java.nio.file.Files.readString(file);
		List<String> day = run(helper, "primordial time daylength 35");
		List<String> night = run(helper, "primordial time nightlength 5");
		List<String> shown = run(helper, "primordial time daylength");
		var saved = obujekuto.primordial.core.config.ConfigLoader.load(Primordial.configDir()).world();
		java.nio.file.Files.writeString(file, before);
		obujekuto.primordial.core.config.ConfigLoader.load(Primordial.configDir());
		helper.assertValueEqual(day, List.of("Day length: 35 minutes"), Component.literal("set day"));
		helper.assertValueEqual(night, List.of("Night length: 5 minutes"), Component.literal("set night"));
		helper.assertValueEqual(shown, day, Component.literal("show day"));
		helper.assertValueEqual(saved.dayMinutes(), 35.0, Component.literal("day in world.json"));
		helper.assertValueEqual(saved.nightMinutes(), 5.0, Component.literal("night in world.json"));
		helper.succeed();
	}

	@GameTest
	public void inspectShowsEnchantmentsAndMobModifiers(GameTestHelper helper) {
		var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
		var registry = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		sword.enchant(registry.getOrThrow(obujekuto.primordial.item.VanillaRanks.SHARPNESS), 10);
		var item = obujekuto.primordial.core.command.InspectCommand.item(sword).stream().map(Component::getString).toList();
		helper.assertTrue(item.size() == 1 && item.getFirst().startsWith("Sharpness X  +4 Damage"), Component.literal("held item: " + item));

		var zombie = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		obujekuto.primordial.mob.MobRarity.assign(zombie, new obujekuto.primordial.core.data.MobData(obujekuto.primordial.rarity.Rarity.RARE,
				List.of(new obujekuto.primordial.rarity.ModifierRoll("fiery", 2, 5))));
		var mob = obujekuto.primordial.core.command.InspectCommand.mob(zombie).stream().map(Component::getString).toList();
		helper.assertTrue(mob.size() == 3 && mob.get(1).startsWith("Rare · Danger ") && mob.get(2).startsWith("Fiery V  200% of hit"), Component.literal("mob: " + mob));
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
