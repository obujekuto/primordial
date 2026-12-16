package obujekuto.primordial;

import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.GearStats;
import obujekuto.primordial.rarity.Rarity;

public class LauncherGameTest {
	private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	@GameTest
	public void powerAndPiercingFitBothLaunchers(GameTestHelper helper) {
		helper.assertTrue(enchantment(helper, Enchantments.POWER).value().canEnchant(new ItemStack(Items.CROSSBOW)), Component.literal("Power on crossbows"));
		helper.assertTrue(enchantment(helper, Enchantments.PIERCING).value().canEnchant(new ItemStack(Items.BOW)), Component.literal("Piercing on bows"));
		helper.succeed();
	}

	@GameTest
	public void quickChargeTopRankStillLoads(GameTestHelper helper) {
		ItemStack crossbow = new ItemStack(Items.CROSSBOW);
		crossbow.enchant(enchantment(helper, Enchantments.QUICK_CHARGE), 10);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertValueEqual(CrossbowItem.getChargeDuration(crossbow, player), 4, Component.literal("Quick Charge X charge ticks"));
		helper.succeed();
	}

	@GameTest
	public void velocityKeepsArrowDamage(GameTestHelper helper) {
		ItemStack bow = new ItemStack(Items.BOW);
		bow.enchant(enchantment(helper, ResourceKey.create(Registries.ENCHANTMENT, Primordial.id("velocity"))), 10);
		Arrow plain = new Arrow(helper.getLevel(), 0, 100, 0, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
		Arrow fast = new Arrow(helper.getLevel(), 0, 100, 0, new ItemStack(Items.ARROW), bow);
		plain.shoot(1, 0, 0, 3, 0);
		fast.shoot(1, 0, 0, 3, 0);
		double speed = fast.getDeltaMovement().length() / plain.getDeltaMovement().length();
		helper.assertTrue(Math.abs(speed - 1.5) < 0.01, Component.literal("Velocity X speed x" + speed));
		helper.succeed();
	}

	@GameTest
	public void enchantDamageGrowsWithItemLevel(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 41;
		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		ItemData.set(sword, new ItemData(Rarity.COMMON, 41, false, Optional.empty()));
		float bonus = GearStats.enchantBonus(3, sword, player);
		helper.assertTrue(Math.abs(bonus - 3 * Math.pow(1.034, 40)) < 0.01, Component.literal("Sharpness V at item level 41: " + bonus));
		helper.succeed();
	}

	@GameTest
	public void topLevelLootNeverRollsLowRanks(GameTestHelper helper) {
		var random = java.util.random.RandomGenerator.getDefault();
		for (int i = 0; i < 20; i++) {
			ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			obujekuto.primordial.item.ItemModifiers.enchant(sword, 80, Rarity.EPIC, helper.getLevel().registryAccess(), random);
			for (var entry : sword.getEnchantments().entrySet()) {
				int top = entry.getKey().value().getMaxLevel();
				helper.assertTrue(entry.getIntValue() >= (top + 1) / 2,
						Component.literal(entry.getKey().getRegisteredName() + " rolled " + entry.getIntValue() + " of " + top));
			}
		}
		helper.succeed();
	}
}
