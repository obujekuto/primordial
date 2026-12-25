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
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.SILK_TOUCH).value().getMaxLevel(), 10, Component.literal("Silk Touch"));
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.MENDING).value().getMaxLevel(), 10, Component.literal("Mending"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.BINDING_CURSE).value().getMaxLevel(), 1, Component.literal("Curse of Binding"));
		helper.succeed();
	}

	@GameTest
	public void mendingAndSilkTouchRanks(GameTestHelper helper) {
		var level = helper.getLevel();
		helper.assertValueEqual(EnchantmentHelper.modifyDurabilityToRepairFromXp(level, enchanted(helper, Items.IRON_PICKAXE, VanillaRanks.MENDING, 5), 10), 15,
				Component.literal("Mending V repairs 1.5 per XP"));
		helper.assertValueEqual(EnchantmentHelper.modifyDurabilityToRepairFromXp(level, enchanted(helper, Items.IRON_PICKAXE, VanillaRanks.MENDING, 10), 10), 30,
				Component.literal("Mending X repairs 3 per XP"));
		helper.assertValueEqual(EnchantmentHelper.processBlockExperience(level, enchanted(helper, Items.IRON_PICKAXE, VanillaRanks.SILK_TOUCH, 5), 10), 0,
				Component.literal("Silk Touch V keeps no XP"));
		helper.assertValueEqual(EnchantmentHelper.processBlockExperience(level, enchanted(helper, Items.IRON_PICKAXE, VanillaRanks.SILK_TOUCH, 10), 10), 10,
				Component.literal("Silk Touch X keeps all XP"));
		helper.succeed();
	}

	@GameTest
	public void aquaAffinityReachesLandSpeed(GameTestHelper helper) {
		String[] line = {"", ""};
		double[] speed = {0, 0};
		int[] ranks = {1, 10};
		for (int i = 0; i < 2; i++) {
			var player = helper.makeMockServerPlayerInLevel();
			ItemStack helmet = enchanted(helper, Items.IRON_HELMET, VanillaRanks.AQUA_AFFINITY, ranks[i]);
			obujekuto.primordial.item.GearStats.apply(helmet);
			for (var entry : helmet.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).modifiers()) {
				if (entry.attribute().equals(net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED)) {
					int index = i;
					entry.display().apply(text -> line[index] = text.getString(), player, entry.attribute(), entry.modifier());
					player.getAttribute(entry.attribute()).addTransientModifier(entry.modifier());
				}
			}
			// the enchantment itself must not add to it, or show a second line
			EnchantmentHelper.forEachModifier(helmet, net.minecraft.world.entity.EquipmentSlot.HEAD, (attribute, modifier) -> player.getAttribute(attribute).addTransientModifier(modifier));
			speed[i] = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED);
		}
		helper.assertValueEqual(line[0], "25% Underwater Mining", Component.literal("tooltip at I"));
		helper.assertValueEqual(line[1], "100% Underwater Mining", Component.literal("tooltip at X"));
		helper.assertTrue(Math.abs(speed[0] - 0.25) < 1e-9 && speed[1] == 1, Component.literal("a quarter of land speed at I, all of it at X: " + speed[0] + ", " + speed[1]));
		helper.succeed();
	}

	@GameTest
	public void multishotIsAChance(GameTestHelper helper) {
		var random = helper.getLevel().getRandom();
		ItemStack crossbow = enchanted(helper, Items.CROSSBOW, VanillaRanks.MULTISHOT, 5);
		helper.assertValueEqual(EnchantmentHelper.processProjectileCount(helper.getLevel(), crossbow, helper.makeMockServerPlayerInLevel(), 1), 1,
				Component.literal("no fixed extra arrows"));
		helper.assertValueEqual(EnchantmentHelper.processProjectileSpread(helper.getLevel(), crossbow, helper.makeMockServerPlayerInLevel(), 0), 1.5f,
				Component.literal("a tight cluster"));
		ItemStack three = enchanted(helper, Items.CROSSBOW, VanillaRanks.MULTISHOT, 3);
		ItemStack ten = enchanted(helper, Items.CROSSBOW, VanillaRanks.MULTISHOT, 10);
		int extra = 0;
		for (int i = 0; i < 1000; i++) {
			helper.assertValueEqual(VanillaRanks.multishotExtra(crossbow, random), 1, Component.literal("Multishot V: one extra arrow"));
			helper.assertValueEqual(VanillaRanks.multishotExtra(ten, random), 2, Component.literal("Multishot X: two extra arrows"));
			extra += VanillaRanks.multishotExtra(three, random);
		}
		helper.assertTrue(extra > 500 && extra < 700, Component.literal("Multishot III: one extra arrow 60% of the time, was " + extra));
		helper.succeed();
	}

	@GameTest
	public void ranksFollowTheSheet(GameTestHelper helper) {
		var level = helper.getLevel();
		var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new net.minecraft.core.BlockPos(1, 2, 1));
		var source = level.damageSources().generic();
		helper.assertValueEqual(EnchantmentHelper.modifyDamage(level, enchanted(helper, Items.IRON_SWORD, VanillaRanks.SHARPNESS, 10), pig, source, 0), 4f,
				Component.literal("Sharpness X: +4"));
		helper.assertTrue(Math.abs(EnchantmentHelper.modifyDamage(level, enchanted(helper, Items.IRON_SWORD, VanillaRanks.SHARPNESS, 1), pig, source, 0) - 0.4f) < 0.001,
				Component.literal("Sharpness I: +0.4"));
		var fortune = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(VanillaRanks.FORTUNE);
		int total = 0;
		for (int i = 0; i < 1000; i++) {
			int rolled = VanillaRanks.rolledLevel(fortune, 5, level.getRandom());
			helper.assertTrue(rolled == 1 || rolled == 2, Component.literal("Fortune V is 1.5 levels"));
			total += rolled;
		}
		helper.assertTrue(total > 1400 && total < 1600, Component.literal("Fortune V averages 1.5, was " + total / 1000.0));
		helper.succeed();
	}

	@GameTest
	public void infinityRanks(GameTestHelper helper) {
		ItemStack five = enchanted(helper, Items.BOW, VanillaRanks.INFINITY, 5);
		int saved = 0;
		ItemStack ten = enchanted(helper, Items.BOW, VanillaRanks.INFINITY, 10);
		for (int i = 0; i < 1000; i++) {
			helper.assertValueEqual(VanillaRanks.ammoUse(ten, new ItemStack(Items.ARROW), 1, 0), 0, Component.literal("X saves plain arrows"));
			helper.assertValueEqual(VanillaRanks.ammoUse(ten, new ItemStack(Items.SPECTRAL_ARROW), 1, 1), 1, Component.literal("X uses spectral arrows"));
			saved += 1 - VanillaRanks.ammoUse(five, new ItemStack(Items.ARROW), 1, 0);
		}
		helper.assertTrue(saved > 400 && saved < 600, Component.literal("V saves half the plain arrows: " + saved));
		helper.succeed();
	}
}
