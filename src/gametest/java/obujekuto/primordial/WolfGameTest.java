package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import java.util.List;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.VanillaRanks;

public class WolfGameTest {
	@GameTest
	public void wolfArmorTakesWolfEnchantments(GameTestHelper helper) {
		ItemStack armor = new ItemStack(Items.WOLF_ARMOR);
		helper.assertValueEqual(ItemModifiers.type(armor), "wolf_armor", Component.literal("type"));
		helper.assertTrue(armor.canBeEnchantedWith(TestItems.enchantment(helper, "vital"), EnchantingContext.ACCEPTABLE), Component.literal("Vital"));
		helper.assertTrue(armor.canBeEnchantedWith(TestItems.enchantment(helper, "savage"), EnchantingContext.ACCEPTABLE), Component.literal("Savage"));
		helper.assertFalse(armor.canBeEnchantedWith(TestItems.enchantment(helper, "keen"), EnchantingContext.ACCEPTABLE), Component.literal("no Keen"));
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		// the vanilla enchantments that do something on a wolf
		for (var copy : List.of(VanillaRanks.BLAST_PROTECTION, VanillaRanks.THORNS, VanillaRanks.UNBREAKING, VanillaRanks.MENDING,
				Enchantments.BINDING_CURSE, Enchantments.VANISHING_CURSE)) {
			helper.assertTrue(armor.canBeEnchantedWith(enchantments.getOrThrow(copy), EnchantingContext.ACCEPTABLE), Component.literal(copy.identifier().toString()));
		}
		helper.assertFalse(armor.canBeEnchantedWith(enchantments.getOrThrow(VanillaRanks.MELEE_PROTECTION), EnchantingContext.ACCEPTABLE),
				Component.literal("no Melee Protection: wolf armor takes melee hits whole"));
		helper.assertFalse(armor.canBeEnchantedWith(enchantments.getOrThrow(VanillaRanks.PROJECTILE_PROTECTION), EnchantingContext.ACCEPTABLE),
				Component.literal("no Projectile Protection"));
		helper.assertTrue(armor.isEnchantable(), Component.literal("enchanting table"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void wolfArmorEnchantmentsWorkOnTheWolf(GameTestHelper helper) {
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		double health = wolf.getMaxHealth();
		double armorPoints = wolf.getAttributeValue(Attributes.ARMOR);
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 10, "vital", "reinforced", "savage", "poison_protection");
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(wolf.getMaxHealth() > health, Component.literal("Vital: " + health + " → " + wolf.getMaxHealth()));
			helper.assertTrue(wolf.getAttributeValue(Attributes.ARMOR) > armorPoints + 3, Component.literal("Reinforced on top of the armor"));
			Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(3, 2, 3));
			float bite = ItemEffects.wolfBite(4, wolf.damageSources().mobAttack(wolf));
			helper.assertValueEqual(bite, (float) (4 * (1 + ItemEffects.value(armor, "savage"))), Component.literal("Savage bite"));
			helper.assertValueEqual(ItemEffects.wolfBite(4, wolf.damageSources().mobAttack(zombie)), 4f, Component.literal("others' hits unchanged"));
			helper.assertTrue(Elements.resistance(wolf, Elements.Element.POISON) > 0, Component.literal("Poison Protection"));
			helper.succeed();
		});
	}

	@GameTest
	public void vanillaCopiesWorkOnWolfArmor(GameTestHelper helper) {
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		var blast = wolf.damageSources().explosion(null, null);
		helper.assertValueEqual(EnchantmentHelper.getDamageProtection(helper.getLevel(), wolf, blast), 0f, Component.literal("no protection unenchanted"));
		ItemStack armor = TestItems.enchanted(helper, Items.WOLF_ARMOR, 5, "blast_protection", "thorns");
		wolf.setItemSlot(EquipmentSlot.BODY, armor);
		helper.assertTrue(EnchantmentHelper.getDamageProtection(helper.getLevel(), wolf, blast) > 0, Component.literal("Blast Protection counts in the body slot"));
		helper.assertValueEqual(armor.getEnchantments().size(), 2, Component.literal("Blast Protection and Thorns stay on"));
		helper.succeed();
	}
}
