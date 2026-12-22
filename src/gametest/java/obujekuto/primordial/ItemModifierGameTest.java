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
import obujekuto.primordial.item.VanillaRanks;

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
	public void loreShowsEnchantmentValues(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 5, "keen", "long_reach");
		ItemModifiers.draw(sword);
		String keen = obujekuto.primordial.rarity.ModifierRolls.format(obujekuto.primordial.item.ItemEffects.value(sword, "keen"), "{}% Crit Chance");
		List<String> lore = sword.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		helper.assertValueEqual(lore, List.of(keen), Component.literal("lore; Long Reach shows as an attribute line"));
		helper.succeed();
	}

	@GameTest
	public void loreShowsEachPiecesInsulation(GameTestHelper helper) {
		ItemStack leather = new ItemStack(Items.LEATHER_CHESTPLATE);
		ItemModifiers.draw(leather);
		helper.assertValueEqual(leather.get(DataComponents.LORE).lines().getFirst().getString(), "+12 Insulation", Component.literal("leather chestplate"));

		ItemStack warm = TestItems.enchanted(helper, Items.LEATHER_CHESTPLATE, 10, "insulated");
		ItemModifiers.draw(warm);
		int insulated = (int) Math.round(obujekuto.primordial.item.ItemEffects.value(warm, "insulated"));
		helper.assertValueEqual(warm.get(DataComponents.LORE).lines().stream().map(Component::getString).toList(),
				List.of("+" + (12 + insulated) + " Insulation"), Component.literal("Insulated folds into the line"));

		ItemStack cool = TestItems.enchanted(helper, Items.IRON_BOOTS, 10, "permeable");
		ItemModifiers.draw(cool);
		int points = 2 - (int) Math.round(obujekuto.primordial.item.ItemEffects.value(cool, "permeable"));
		Component line = cool.get(DataComponents.LORE).lines().getFirst();
		helper.assertValueEqual(line.getString(), points + " Insulation", Component.literal("Permeable iron boots"));
		helper.assertValueEqual(line.getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.RED), Component.literal("negative in red"));

		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		ItemModifiers.draw(sword);
		helper.assertTrue(sword.get(DataComponents.LORE).lines().isEmpty(), Component.literal("no points, no line"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void attributeModifiersApplyUnlessBroken(GameTestHelper helper) {
		ItemStack chestplate = TestItems.enchanted(helper, Items.IRON_CHESTPLATE, 10, "reinforced", "vital");
		ItemModifiers.draw(chestplate);
		helper.assertValueEqual(ItemData.get(chestplate).orElseThrow().rarity(), Rarity.EPIC, Component.literal("ranks 20: Epic"));
		helper.assertValueEqual(chestplate.get(DataComponents.ITEM_NAME).getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.LIGHT_PURPLE),
				Component.literal("Epic name color"));
		List<String> lore = chestplate.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		helper.assertValueEqual(lore, List.of("+3 Insulation"), Component.literal("lore"));

		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		helper.runAfterDelay(2, () -> {
			double plain = zombie.getAttributeValue(Attributes.ARMOR);
			zombie.setItemSlot(EquipmentSlot.CHEST, chestplate);
			helper.runAfterDelay(2, () -> {
				helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), plain + 2, Component.literal("Reinforced X: +2"));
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
		helper.succeedWhen(() -> helper.assertTrue(Math.abs(zombie.getAttributeValue(Attributes.ARMOR) - (base + 2 + 2 + 2 + 0.2)) < 0.001,
				Component.literal("iron helmet and boots plus Reinforced X and I")));
	}

	@GameTest
	public void ranksAndItemTypesComeFromTheConfig(GameTestHelper helper) {
		var keen = TestItems.enchantment(helper, "keen");
		helper.assertValueEqual(keen.value().getMaxLevel(), 10, Component.literal("Keen ranks"));
		helper.assertValueEqual(TestItems.enchantment(helper, "nightsight").value().getMaxLevel(), 10, Component.literal("Nightsight ranks"));
		var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.SHARPNESS).value().getMaxLevel(), 10, Component.literal("Sharpness ranks"));
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.QUICK_CHARGE).value().getMaxLevel(), 10, Component.literal("Quick Charge ranks to X"));
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.LURE).value().getMaxLevel(), 10, Component.literal("Lure ranks to X"));
		helper.assertValueEqual(enchantments.getOrThrow(VanillaRanks.LURE).value().getMaxLevel(), 10, Component.literal("Lure ranks to X"));
		helper.assertTrue(new ItemStack(Items.IRON_SWORD).canBeEnchantedWith(keen, EnchantingContext.ACCEPTABLE), Component.literal("Keen on a sword"));
		helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).canBeEnchantedWith(keen, EnchantingContext.ACCEPTABLE), Component.literal("Keen on a pickaxe"));
		helper.succeed();
	}

	@GameTest
	public void rarityFollowsTheRankSum(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 3, "keen", "savage", "vampiric", "venomous");
		sword.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE), 1);
		ItemModifiers.refresh(sword);
		helper.assertValueEqual(ItemData.get(sword).orElseThrow().rarity(), Rarity.RARE, Component.literal("ranks 12, curses don't count"));

		ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
		book.set(DataComponents.STORED_ENCHANTMENTS, sword.get(DataComponents.ENCHANTMENTS));
		ItemModifiers.refresh(book);
		helper.assertValueEqual(ItemData.get(book).orElseThrow().rarity(), Rarity.RARE, Component.literal("a book counts its stored ranks"));
		helper.assertValueEqual(book.get(DataComponents.ITEM_NAME).getStyle().getColor(), TextColor.fromLegacyFormat(ChatFormatting.AQUA),
				Component.literal("Rare book name color"));
		helper.succeed();
	}

	@GameTest
	public void itemsWithRetiredEnchantmentsLoad(GameTestHelper helper) {
		ItemStack pickaxe = TestItems.enchanted(helper, Items.IRON_PICKAXE, 10, "momentum", "torchbearing", "quenching", "resonant");
		var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
		ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, pickaxe).getOrThrow()).getOrThrow();
		ItemModifiers.refresh(loaded);
		helper.assertTrue(loaded.is(Items.IRON_PICKAXE), Component.literal("item kept"));
		helper.assertValueEqual(obujekuto.primordial.item.ItemEffects.value(loaded, "resonant"), 8.0, Component.literal("its other enchantments work"));
		for (String id : new String[] {"momentum", "torchbearing", "quenching"}) {
			helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).canBeEnchantedWith(TestItems.enchantment(helper, id),
					net.fabricmc.fabric.api.item.v1.EnchantingContext.ACCEPTABLE), Component.literal(id + " no longer offered"));
		}
		helper.assertTrue(new ItemStack(Items.IRON_PICKAXE).canBeEnchantedWith(TestItems.enchantment(helper, "breach"),
				net.fabricmc.fabric.api.item.v1.EnchantingContext.ACCEPTABLE), Component.literal("Breach on pickaxes"));
		helper.succeed();
	}
}
