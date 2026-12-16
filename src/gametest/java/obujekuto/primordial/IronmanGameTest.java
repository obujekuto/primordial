package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import obujekuto.primordial.core.data.PrimordialData;

public class IronmanGameTest {
	@GameTest
	public void ironmenRespawnAtLevelOne(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setExperienceLevels(20);
		var players = helper.getLevel().getServer().getPlayerList();
		ServerPlayer normal = players.respawn(player, false, Entity.RemovalReason.KILLED);
		helper.assertValueEqual(normal.experienceLevel, 20, Component.literal("a normal player keeps their level"));

		normal.setAttached(PrimordialData.PLAYER, normal.getAttachedOrCreate(PrimordialData.PLAYER).withIronman(true));
		ServerPlayer ironman = players.respawn(normal, false, Entity.RemovalReason.KILLED);
		helper.assertValueEqual(ironman.experienceLevel, 0, Component.literal("an Ironman drops to level 1"));
		helper.assertTrue(ironman.getAttachedOrCreate(PrimordialData.PLAYER).ironman(), Component.literal("still an Ironman"));
		helper.succeed();
	}
}
