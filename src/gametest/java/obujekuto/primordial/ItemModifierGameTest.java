package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.rarity.Rarity;
import obujekuto.primordial.item.ItemModifiers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.registries.Registries;
import obujekuto.primordial.core.data.ItemData;

public class ItemModifierGameTest {
	@GameTest
	public void itemTypesComeFromTags(GameTestHelper helper) {
		helper.assertValueEqual(ItemModifiers.type(new ItemStack(Items.TURTLE_HELMET)), "helmet", Component.literal("turtle shell"));
		helper.assertValueEqual(ItemModifiers.type(new ItemStack(Items.ELYTRA)), "elytra", Component.literal("elytra"));
		helper.assertValueEqual(ItemModifiers.type(new ItemStack(Items.NETHERITE_AXE)), "axe", Component.literal("axe"));
		helper.assertValueEqual(ItemModifiers.type(new ItemStack(Items.FISHING_ROD)), "fishing_rod", Component.literal("fishing rod"));
		helper.assertTrue(ItemModifiers.type(new ItemStack(Items.STICK)) == null, Component.literal("sticks have no type"));
		helper.succeed();
	}

	@GameTest
	public void loreShowsEnchantmentValuesAndTheLevelNeeded(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 5, "keen", "long_reach");
		ItemData.set(sword, new ItemData(Rarity.COMMON, 50, false, java.util.Optional.empty()));
		var player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 1;
		ItemModifiers.draw(sword, player);
		String keen = obujekuto.primordial.rarity.ModifierRolls.format(obujekuto.primordial.item.ItemEffects.value(sword, "keen"), "{}% Crit Chance");
		int needed = 50 - obujekuto.primordial.core.config.PrimordialConfig.get().levels().gearLevelAllowance();
		List<String> lore = sword.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		helper.assertValueEqual(lore, List.of("Requires level " + needed, keen), Component.literal("lore; Long Reach shows as an attribute line"));
		player.experienceLevel = 50;
		ItemModifiers.draw(sword, player);
		helper.assertValueEqual(sword.get(DataComponents.LORE).lines().getFirst().getString(), "Item level 50", Component.literal("usable"));
		helper.succeed();
	}

	@GameTest
	public void loreShowsEachPiecesInsulation(GameTestHelper helper) {
		ItemStack leather = new ItemStack(Items.LEATHER_CHESTPLATE);
		ItemModifiers.draw(leather);
		helper.assertValueEqual(leather.get(DataComponents.LORE).lines().getFirst().getString(), "+5 Insulation", Component.literal("leather chestplate"));

		ItemStack warm = TestItems.enchanted(helper, Items.LEATHER_CHESTPLATE, 10, "insulated");
		ItemModifiers.draw(warm);
		int insulated = (int) Math.round(obujekuto.primordial.item.ItemEffects.value(warm, "insulated"));
		helper.assertValueEqual(warm.get(DataComponents.LORE).lines().stream().map(Component::getString).toList(),
				List.of("+" + (5 + insulated) + " Insulation"), Component.literal("Insulated folds into the line"));

		ItemStack cool = TestItems.enchanted(helper, Items.IRON_BOOTS, 10, "breathable");
		ItemModifiers.draw(cool);
		int points = 1 - (int) Math.round(obujekuto.primordial.item.ItemEffects.value(cool, "breathable"));
		Component line = cool.get(DataComponents.LORE).lines().getFirst();
		helper.assertValueEqual(line.getString(), points + " Insulation", Component.literal("Breathable iron boots"));
		helper.assertValueEqual(line.getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.RED), Component.literal("negative in red"));

		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		ItemModifiers.draw(sword);
		helper.assertTrue(sword.get(DataComponents.LORE).lines().isEmpty(), Component.literal("no points, no line"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void attributeModifiersApplyUnlessBroken(GameTestHelper helper) {
		ItemStack chestplate = TestItems.enchanted(helper, Items.IRON_CHESTPLATE, 10, "reinforced", "vital");
		ItemData.set(chestplate, new ItemData(Rarity.COMMON, 50, false, java.util.Optional.empty()));
		ItemModifiers.draw(chestplate);
		helper.assertValueEqual(ItemData.get(chestplate).orElseThrow().rarity(), Rarity.UNCOMMON, Component.literal("rarity"));
		helper.assertValueEqual(chestplate.get(DataComponents.ITEM_NAME).getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.YELLOW),
				Component.literal("Uncommon name color"));
		List<String> lore = chestplate.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		helper.assertValueEqual(lore, List.of("Item level 50", "+2 Insulation"), Component.literal("lore"));

		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		helper.runAfterDelay(2, () -> {
			double plain = zombie.getAttributeValue(Attributes.ARMOR);
			zombie.setItemSlot(EquipmentSlot.CHEST, chestplate);
			helper.runAfterDelay(2, () -> {
				helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), plain + 3, Component.literal("Reinforced +3"));
				chestplate.setDamageValue(chestplate.getMaxDamage());
				helper.runAfterDelay(2, () -> {
					helper.assertTrue(zombie.getAttributeValue(Attributes.ARMOR) < plain, Component.literal("Broken chestplate gives nothing"));
					helper.succeed();
				});
			});
		});
	}

	@GameTest
	public void armorModifiersUseTheirOwnSlot(GameTestHelper helper) {
		ItemStack helmet = TestItems.enchanted(helper, Items.IRON_HELMET, 10, "reinforced");
		ItemStack boots = TestItems.enchanted(helper, Items.IRON_BOOTS, 1, "reinforced");
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		double base = zombie.getAttributeValue(Attributes.ARMOR);
		zombie.setItemSlot(EquipmentSlot.HEAD, helmet);
		zombie.setItemSlot(EquipmentSlot.FEET, boots);
		helper.succeedWhen(() -> helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), base + 3 + 3 + 3 + 1, Component.literal("iron helmet and boots plus Reinforced X and I")));
	}

	@GameTest
	public void ranksAndItemTypesComeFromTheConfig(GameTestHelper helper) {
		var keen = TestItems.enchantment(helper, "keen");
		helper.assertValueEqual(keen.value().getMaxLevel(), 10, Component.literal("Keen ranks"));
		helper.assertValueEqual(TestItems.enchantment(helper, "nightsight").value().getMaxLevel(), 1, Component.literal("Nightsight ranks"));
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.SHARPNESS).value().getMaxLevel(), 10, Component.literal("Sharpness ranks"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.QUICK_CHARGE).value().getMaxLevel(), 10, Component.literal("Quick Charge ranks to X"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.LURE).value().getMaxLevel(), 3, Component.literal("Lure keeps its top"));
		helper.assertValueEqual(enchantments.getOrThrow(Enchantments.LURE).value().getMaxLevel(), 3, Component.literal("Lure keeps its top"));
		helper.assertTrue(new ItemStack(Items.IRON_SWORD).canBeEnchantedWith(keen, EnchantingContext.ACCEPTABLE), Component.literal("Keen on a sword"));
		helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).canBeEnchantedWith(keen, EnchantingContext.ACCEPTABLE), Component.literal("Keen on a pickaxe"));
		helper.succeed();
	}

	@GameTest
	public void rarityFollowsEnchantmentCount(GameTestHelper helper) {
		helper.assertValueEqual(Rarity.forEnchantments(0), Rarity.COMMON, Component.literal("0"));
		helper.assertValueEqual(Rarity.forEnchantments(3), Rarity.UNCOMMON, Component.literal("3"));
		helper.assertValueEqual(Rarity.forEnchantments(4), Rarity.RARE, Component.literal("4"));
		helper.assertValueEqual(Rarity.forEnchantments(7), Rarity.EPIC, Component.literal("7"));
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 1, "keen", "savage", "vampiric", "venomous");
		sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE), 1);
		ItemModifiers.refresh(sword, null);
		helper.assertValueEqual(ItemData.get(sword).orElseThrow().rarity(), Rarity.RARE, Component.literal("four, curses don't count"));
		helper.succeed();
	}
}
