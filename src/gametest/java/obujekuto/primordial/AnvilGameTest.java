package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.item.VanillaRanks;

public class AnvilGameTest {
	private static AnvilMenu anvil(GameTestHelper helper, ItemStack left, ItemStack right) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(left);
		menu.getSlot(1).set(right);
		menu.createResult();
		return menu;
	}

	@GameTest
	public void repairsAreFreeAndAddNoPriorWork(GameTestHelper helper) {
		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		sword.setDamageValue(1000);
		sword.set(DataComponents.REPAIR_COST, 3);
		AnvilMenu menu = anvil(helper, sword, new ItemStack(Items.DIAMOND));
		ItemStack result = menu.getSlot(2).getItem();
		helper.assertTrue(result.getDamageValue() < 1000, Component.literal("repaired"));
		helper.assertValueEqual(menu.getCost(), 0, Component.literal("no levels"));
		helper.assertValueEqual(result.get(DataComponents.REPAIR_COST), 3, Component.literal("no prior-work penalty"));
		helper.assertTrue(menu.getSlot(2).mayPickup(helper.makeMockServerPlayerInLevel()), Component.literal("can be taken at level 0"));
		helper.succeed();
	}

	@GameTest
	public void costsStopAtFortyLevels(GameTestHelper helper) {
		Holder<Enchantment> sharpness = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(VanillaRanks.SHARPNESS);
		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		sword.set(DataComponents.REPAIR_COST, 100);
		AnvilMenu menu = anvil(helper, sword, EnchantmentHelper.createBook(new EnchantmentInstance(sharpness, 5)));
		helper.assertFalse(menu.getSlot(2).getItem().isEmpty(), Component.literal("a result"));
		helper.assertValueEqual(menu.getCost(), 40, Component.literal("capped cost"));
		// a FakePlayer is in survival; mock players are creative and could take anything
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel());
		player.experienceLevel = 39;
		helper.assertFalse(menu.getSlot(2).mayPickup(player), Component.literal("39 levels aren't enough"));
		player.experienceLevel = 40;
		helper.assertTrue(menu.getSlot(2).mayPickup(player), Component.literal("40 levels are"));
		player.experienceLevel = 0;
		helper.succeed();
	}
}
