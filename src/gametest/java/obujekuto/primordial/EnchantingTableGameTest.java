package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import obujekuto.primordial.season.Seasons;

public class EnchantingTableGameTest {
	private static final int[] HIGHEST = {3, 5, 6};

	@GameTest
	public void theGreenNumberIsThePriceAndBuysRanks(GameTestHelper helper) {
		BlockPos table = new BlockPos(3, 2, 3);
		helper.setBlock(table, Blocks.ENCHANTING_TABLE);
		EnchantingTableBlock.BOOKSHELF_OFFSETS.forEach(offset -> helper.setBlock(table.offset(offset), Blocks.BOOKSHELF));
		var player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		for (Item item : new Item[] {Items.DIAMOND_SWORD, Items.GOLDEN_CHESTPLATE, Items.BOOK}) {
			for (int row = 0; row < 3; row++) {
				EnchantmentMenu menu = new EnchantmentMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(table)));
				menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
				menu.getSlot(0).set(new ItemStack(item));
				int price = menu.costs[row];
				String what = item + " row " + row + " for " + price;
				helper.assertTrue(price > 0 && (row < 2 || price == 30), Component.literal(what));
				player.experienceLevel = 40;
				helper.assertTrue(menu.clickMenuButton(player, row), Component.literal(what));
				helper.assertValueEqual(player.experienceLevel, 40 - price, Component.literal("levels left, " + what));
				int ranks = 0;
				for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(menu.getSlot(0).getItem()).entrySet()) {
					ranks += entry.getIntValue();
					helper.assertTrue(entry.getIntValue() <= HIGHEST[row], Component.literal("rank " + entry.getIntValue() + ", " + what));
				}
				helper.assertTrue(ranks >= Math.max(1, (int) (price / 1.5 * 0.8)), Component.literal(ranks + " ranks, " + what));
			}
		}
		helper.succeed();
	}

	@GameTest
	public void offersChangeEachMorning(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		int today = new EnchantmentMenu(0, player.getInventory()).getEnchantmentSeed();
		helper.assertValueEqual(new EnchantmentMenu(0, player.getInventory()).getEnchantmentSeed(), today, Component.literal("same offers all day"));
		Seasons.skipDays(helper.getLevel().getServer(), 1);
		int tomorrow = new EnchantmentMenu(0, player.getInventory()).getEnchantmentSeed();
		Seasons.skipDays(helper.getLevel().getServer(), -1);
		helper.assertTrue(today != tomorrow, Component.literal("new offers the next day"));
		helper.succeed();
	}
}
