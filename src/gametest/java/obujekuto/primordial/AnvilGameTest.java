package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.item.ItemModifiers;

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
		helper.assertValueEqual(result.get(DataComponents.REPAIR_COST), 0, Component.literal("no prior-work penalty"));
		helper.assertTrue(menu.getSlot(2).mayPickup(helper.makeMockServerPlayerInLevel()), Component.literal("can be taken at level 0"));
		helper.succeed();
	}

	@GameTest
	public void onlyGainedRanksCostLevels(GameTestHelper helper) {
		ItemStack sword = enchanted(helper, Items.DIAMOND_SWORD, "sharpness", 4, "unbreaking", 3);
		price(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "savage", 4), 4, "moving Savage IV");
		price(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", 4), 1, "making Sharpness V");
		price(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", 6), 2, "Sharpness IV to VI");
		price(helper, sword, enchanted(helper, Items.DIAMOND_SWORD, "savage", 4, "swift_strike", 3), 7, "sword onto sword");
		price(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "smite", 5, "savage", 2), 2, "conflicting Smite is free");
		price(helper, enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", 3), enchanted(helper, Items.ENCHANTED_BOOK, "savage", 4, "sharpness", 5), 0, "merging books");
		for (int rank = 6; rank <= 10; rank++) {
			ItemStack book = enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", rank - 1);
			price(helper, book, book.copy(), (rank - 5) * 5, "making rank " + rank);
		}
		helper.assertTrue(anvil(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", 2)).getSlot(2).getItem().isEmpty(),
				Component.literal("a book that adds nothing isn't used up"));
		helper.succeed();
	}

	@GameTest
	public void costsStopBelowTooExpensive(GameTestHelper helper) {
		price(helper, new ItemStack(Items.DIAMOND_SWORD), enchanted(helper, Items.ENCHANTED_BOOK, "sharpness", 10, "savage", 10, "swift_strike", 10, "looting", 10), 39, "capped cost");
		helper.succeed();
	}

	@GameTest
	public void itemsHoldEightEnchantmentsAndCursesOnTop(GameTestHelper helper) {
		ItemStack sword = enchanted(helper, Items.DIAMOND_SWORD, "sharpness", 1, "savage", 1, "swift_strike", 1, "looting", 1, "unbreaking", 1, "keen", 1, "knockback", 1);
		ItemStack full = anvil(helper, sword, enchanted(helper, Items.ENCHANTED_BOOK, "executing", 1)).getSlot(2).getItem();
		helper.assertValueEqual(ItemModifiers.enchantmentCount(full), 8, Component.literal("an eighth enchantment"));
		helper.assertTrue(anvil(helper, full, enchanted(helper, Items.ENCHANTED_BOOK, "mending", 1)).getSlot(2).getItem().isEmpty(), Component.literal("no ninth"));
		ItemStack curse = new ItemStack(Items.ENCHANTED_BOOK);
		curse.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE), 1);
		ItemStack cursed = anvil(helper, full, curse).getSlot(2).getItem();
		helper.assertValueEqual(cursed.getEnchantments().size(), 9, Component.literal("a curse on top of eight"));
		helper.succeed();
	}

	private static void price(GameTestHelper helper, ItemStack left, ItemStack right, int levels, String what) {
		left.set(DataComponents.REPAIR_COST, 7);
		AnvilMenu menu = anvil(helper, left, right);
		helper.assertFalse(menu.getSlot(2).getItem().isEmpty(), Component.literal("a result for " + what));
		helper.assertValueEqual(menu.getCost(), levels, Component.literal(what));
	}

	private static ItemStack enchanted(GameTestHelper helper, Item item, Object... enchantments) {
		ItemStack stack = new ItemStack(item);
		for (int i = 0; i < enchantments.length; i += 2) {
			stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
					.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Primordial.id((String) enchantments[i]))), (Integer) enchantments[i + 1]);
		}
		return stack;
	}
}
