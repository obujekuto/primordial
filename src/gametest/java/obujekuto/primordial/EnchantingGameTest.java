package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

public class EnchantingGameTest {
	@GameTest
	public void enchantingCostsLapisNotLevels(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, Blocks.ENCHANTING_TABLE);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.experienceLevel = 30;
		EnchantmentMenu menu = new EnchantmentMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
		menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
		menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 19));
		helper.assertTrue(menu.costs[0] > 0, Component.literal("option 1 offered"));
		helper.assertFalse(menu.clickMenuButton(player, 0), Component.literal("19 Lapis isn't enough"));
		menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 25));
		helper.assertTrue(menu.clickMenuButton(player, 0), Component.literal("20 Lapis enchants"));
		helper.assertTrue(menu.getSlot(0).getItem().isEnchanted(), Component.literal("sword enchanted"));
		helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 5, Component.literal("Lapis left"));
		helper.assertValueEqual(player.experienceLevel, 30, Component.literal("level kept"));
		helper.succeed();
	}

	@GameTest
	public void anvilRepairTakesTripleMaterialsAndNoLevels(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, Blocks.ANVIL);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.experienceLevel = 30;
		AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
		ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
		int max = pickaxe.getMaxDamage();
		pickaxe.setDamageValue(max - 1);
		menu.getSlot(0).set(pickaxe);
		menu.getSlot(1).set(new ItemStack(Items.IRON_INGOT, 7));
		ItemStack result = menu.getSlot(2).getItem();
		helper.assertValueEqual(result.getDamageValue(), max - 1 - 2 * (max / 4), Component.literal("7 ingots repair 50%"));
		menu.getSlot(2).onTake(player, result);
		helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 1, Component.literal("ingots left"));
		helper.assertValueEqual(player.experienceLevel, 30, Component.literal("level kept"));
		helper.succeed();
	}
}
