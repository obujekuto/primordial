package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import obujekuto.primordial.item.VanillaRanks;

public class VanillaRankGameTest {
	private static ItemStack enchanted(GameTestHelper helper, Item item, ResourceKey<Enchantment> key, int rank) {
		ItemStack stack = new ItemStack(item);
		stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key), rank);
		return stack;
	}

	@GameTest
	public void oneLevelEnchantmentsGetRanksExceptCurses(GameTestHelper helper) {
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.SILK_TOUCH).value().getMaxLevel(), 10, Component.literal("Silk Touch"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.MENDING).value().getMaxLevel(), 10, Component.literal("Mending"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.BINDING_CURSE).value().getMaxLevel(), 1, Component.literal("Curse of Binding"));
		helper.succeed();
	}

	@GameTest
	public void rankFiveMatchesVanilla(GameTestHelper helper) {
		var level = helper.getLevel();
		helper.assertValueEqual(EnchantmentHelper.modifyDurabilityToRepairFromXp(level, enchanted(helper, Items.IRON_PICKAXE, Enchantments.MENDING, 5), 10), 20,
				Component.literal("Mending V repairs 2 per XP"));
		helper.assertValueEqual(EnchantmentHelper.modifyDurabilityToRepairFromXp(level, enchanted(helper, Items.IRON_PICKAXE, Enchantments.MENDING, 10), 10), 40,
				Component.literal("Mending X repairs 4 per XP"));
		helper.assertValueEqual(EnchantmentHelper.processBlockExperience(level, enchanted(helper, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 5), 10), 0,
				Component.literal("Silk Touch V keeps no XP"));
		helper.assertValueEqual(EnchantmentHelper.processBlockExperience(level, enchanted(helper, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 10), 10), 10,
				Component.literal("Silk Touch X keeps all XP"));
		ItemStack crossbow = enchanted(helper, Items.CROSSBOW, Enchantments.MULTISHOT, 5);
		helper.assertValueEqual(EnchantmentHelper.processProjectileCount(level, crossbow, helper.makeMockServerPlayerInLevel(), 1), 3,
				Component.literal("Multishot V fires 3"));
		helper.assertValueEqual(EnchantmentHelper.processProjectileCount(level, enchanted(helper, Items.CROSSBOW, Enchantments.MULTISHOT, 10),
				helper.makeMockServerPlayerInLevel(), 1), 6, Component.literal("Multishot X fires 6"));
		helper.succeed();
	}

	@GameTest
	public void infinityRanks(GameTestHelper helper) {
		ItemStack five = enchanted(helper, Items.BOW, Enchantments.INFINITY, 5);
		ItemStack ten = enchanted(helper, Items.BOW, Enchantments.INFINITY, 10);
		for (int i = 0; i < 20; i++) {
			helper.assertValueEqual(VanillaRanks.ammoUse(five, new ItemStack(Items.ARROW), 1, 0), 0, Component.literal("V saves plain arrows"));
			helper.assertValueEqual(VanillaRanks.ammoUse(five, new ItemStack(Items.SPECTRAL_ARROW), 1, 1), 1, Component.literal("V uses spectral arrows"));
			helper.assertValueEqual(VanillaRanks.ammoUse(ten, new ItemStack(Items.SPECTRAL_ARROW), 1, 1), 0, Component.literal("X saves spectral arrows"));
		}
		helper.succeed();
	}
}
