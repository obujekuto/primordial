package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.core.data.PrimordialData;

public class IronmanGameTest {
	@GameTest
	public void ironmenHaveHalfHealthAndDropNoXp(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setExperienceLevels(20);
		helper.assertTrue(player.getExperienceReward(helper.getLevel(), null) > 0, Component.literal("a normal player drops XP"));
		var commands = helper.getLevel().getServer().getCommands();
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman");
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman");
		helper.assertTrue(player.getAttachedOrCreate(PrimordialData.PLAYER).ironman(), Component.literal("an Ironman after confirming"));
		helper.assertValueEqual(player.getMaxHealth(), 10f, Component.literal("half health"));
		helper.assertValueEqual(player.getExperienceReward(helper.getLevel(), null), 0, Component.literal("an Ironman drops no XP"));

		// respawning copies the player into a fresh one; mock players share a UUID, so copy by hand instead of PlayerList.respawn
		ServerPlayer respawned = helper.makeMockServerPlayerInLevel();
		respawned.restoreFrom(player, false);
		helper.assertValueEqual(respawned.experienceLevel, 0, Component.literal("an Ironman loses all XP"));
		helper.succeed();
	}
}
