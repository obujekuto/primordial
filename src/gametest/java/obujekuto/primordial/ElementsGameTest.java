package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.rarity.Rarity;

public class ElementsGameTest {
	private static Holder<Enchantment> enchantment(GameTestHelper helper, Identifier id) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, id));
	}

	@GameTest
	public void elementsFollowTheHitAndPoisonNeverKills(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.enchant(enchantment(helper, Primordial.id("withering")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, sword);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(pig.getHealth(), 2f, Component.literal("a 4 damage hit and wither X's 4 more"));

		var poisoned = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 3));
		poisoned.setHealth(6);
		ItemStack dagger = new ItemStack(Items.IRON_SWORD);
		dagger.enchant(enchantment(helper, Primordial.id("venomous")), 10);
		player.setItemInHand(InteractionHand.MAIN_HAND, dagger);
		poisoned.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(poisoned.getHealth(), 1f, Component.literal("poison stops the pig at 1 health"));
		helper.succeed();
	}

	@GameTest
	public void physicalProtectionIgnoresElements(GameTestHelper helper) {
		// pigs get no modifiers, so no resistances of their own
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		pig.setHealth(10);
		ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
		chestplate.enchant(enchantment(helper, Identifier.withDefaultNamespace("protection")), 4);
		pig.setItemSlot(EquipmentSlot.CHEST, chestplate);
		var level = helper.getLevel();
		var wither = new net.minecraft.world.damagesource.DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, Primordial.id("wither"))));
		pig.hurtServer(level, wither, 4);
		helper.assertValueEqual(pig.getHealth(), 6f, Component.literal("a wither hit ignores armor and Physical Protection"));
		var cactus = level.damageSources().cactus();
		var fall = level.damageSources().fall();
		helper.assertTrue(net.minecraft.world.item.enchantment.EnchantmentHelper.getDamageProtection(level, pig, cactus) > 0,
				Component.literal("Physical Protection counts against cactus"));
		helper.assertValueEqual(net.minecraft.world.item.enchantment.EnchantmentHelper.getDamageProtection(level, pig, fall), 0f,
				Component.literal("Physical Protection leaves falls to Feather Falling"));
		helper.succeed();
	}

	@GameTest
	public void fullSetsReachTheCap(GameTestHelper helper) {
		var level = helper.getLevel();
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		var protection = enchantment(helper, Identifier.withDefaultNamespace("protection"));
		for (var slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
			ItemStack piece = new ItemStack(Items.IRON_BOOTS);
			piece.enchant(protection, 10);
			pig.setItemSlot(slot, piece);
		}
		helper.assertValueEqual(net.minecraft.world.item.enchantment.EnchantmentHelper.getDamageProtection(level, pig, level.damageSources().cactus()), 20f,
				Component.literal("four pieces of Physical Protection X: 20 points, the 80% cap"));
		ItemStack boots = new ItemStack(Items.IRON_BOOTS);
		boots.enchant(enchantment(helper, Identifier.withDefaultNamespace("feather_falling")), 10);
		pig.setItemSlot(EquipmentSlot.FEET, boots);
		helper.assertValueEqual(net.minecraft.world.item.enchantment.EnchantmentHelper.getDamageProtection(level, pig, level.damageSources().fall()), 20f,
				Component.literal("Feather Falling X boots alone reach the cap"));
		helper.succeed();
	}

	@GameTest
	public void protectionsResistTheirElement(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		chestplate.enchant(enchantment(helper, Primordial.id("poison_protection")), 10);
		player.setItemSlot(EquipmentSlot.CHEST, chestplate);
		helper.assertValueEqual(Elements.resistance(player, Elements.Element.POISON), 0.2, Component.literal("Poison Protection X"));
		for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.CHEST)) {
			ItemStack piece = player.getItemBySlot(slot).isEmpty() ? new ItemStack(Items.IRON_BOOTS) : player.getItemBySlot(slot);
			piece.enchant(enchantment(helper, Identifier.withDefaultNamespace("fire_protection")), 10);
			player.setItemSlot(slot, piece);
		}
		helper.assertValueEqual(Elements.resistance(player, Elements.Element.FIRE), 0.8, Component.literal("four Fire Protection X pieces hit the cap"));
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		helper.assertValueEqual(Elements.resistance(zombie, Elements.Element.POISON), 1.0, Component.literal("undead ignore poison"));
		helper.succeed();
	}

	@GameTest
	public void frostSlowsAttacks(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		double before = player.getAttributeValue(Attributes.ATTACK_SPEED);
		player.addEffect(new MobEffectInstance(MobEffects.FREEZING, 100));
		helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_SPEED) < before, Component.literal("attack speed while freezing"));
		helper.succeed();
	}

	@GameTest
	public void rareAndEpicMobsDropHigherItemLevels(GameTestHelper helper) {
		helper.assertValueEqual(new MobData(40, Rarity.COMMON, List.of()).dropLevel(), 40, Component.literal("common"));
		helper.assertValueEqual(new MobData(40, Rarity.RARE, List.of()).dropLevel(), 41, Component.literal("rare"));
		helper.assertValueEqual(new MobData(40, Rarity.EPIC, List.of()).dropLevel(), 42, Component.literal("epic"));
		helper.succeed();
	}
}
