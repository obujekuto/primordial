package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.core.data.PrimordialData;

public class IronmanGameTest {
	@GameTest
	public void ironmenHaveHalfHealthAndDropNoXp(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setExperienceLevels(20);
		helper.assertTrue(player.getExperienceReward(helper.getLevel(), null) > 0, Component.literal("a normal player drops XP"));
		var commands = helper.getLevel().getServer().getCommands();
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman");
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman confirm");
		helper.assertFalse(player.getAttachedOrCreate(PrimordialData.PLAYER).ironman(), Component.literal("refused above level 1"));
		player.setExperienceLevels(1);
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman");
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman");
		helper.assertFalse(player.getAttachedOrCreate(PrimordialData.PLAYER).ironman(), Component.literal("asking twice doesn't confirm"));
		commands.performPrefixedCommand(player.createCommandSourceStack(), "primordial ironman confirm");
		player.setExperienceLevels(20);
		helper.assertTrue(player.getAttachedOrCreate(PrimordialData.PLAYER).ironman(), Component.literal("an Ironman after confirming"));
		helper.assertValueEqual(player.getMaxHealth(), 10f, Component.literal("half health"));
		helper.assertValueEqual(player.getDisplayName().getString(), "💀 " + player.getScoreboardName(), Component.literal("name"));
		helper.assertValueEqual(player.getExperienceReward(helper.getLevel(), null), 0, Component.literal("an Ironman drops no XP"));

		// respawning copies the player into a fresh one; mock players share a UUID, so copy by hand instead of PlayerList.respawn
		ServerPlayer respawned = helper.makeMockServerPlayerInLevel();
		respawned.restoreFrom(player, false);
		helper.assertValueEqual(respawned.experienceLevel, 0, Component.literal("an Ironman loses all XP"));
		helper.succeed();
	}

	@GameTest
	public void ironmenLoseTheirItemsOnDeath(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		// mock players share a UUID, so the ask-and-confirm command could clash with the other test; set the flag directly
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withIronman(true, 0));
		player.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		helper.assertFalse(player.getInventory().isEmpty(), Component.literal("holding items"));
		int before = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2)).size();
		// mock players are creative and can't be hurt, so die directly
		player.setHealth(0);
		player.die(player.damageSources().generic());
		helper.assertTrue(player.getInventory().isEmpty(), Component.literal("inventory, armor and offhand gone"));
		helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(2)).size(), before,
				Component.literal("nothing dropped"));
		helper.succeed();
	}
}
