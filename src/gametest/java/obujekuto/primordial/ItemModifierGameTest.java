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
import net.minecraft.world.item.Rarity;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierRoll;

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

	@GameTest(maxTicks = 40)
	public void attributeModifiersApplyUnlessBroken(GameTestHelper helper) {
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		ItemModifiers.apply(chestplate, 50, List.of(new ModifierRoll("reinforced", 3), new ModifierRoll("vital", 2)));
		helper.assertValueEqual(chestplate.get(DataComponents.RARITY), Rarity.UNCOMMON, Component.literal("rarity"));
		List<String> lore = chestplate.get(DataComponents.LORE).lines().stream().map(Component::getString).toList();
		helper.assertValueEqual(lore, List.of("+3 Armor", "+2 Max Health", "Item level 50"), Component.literal("lore"));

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
		ItemStack helmet = new ItemStack(Items.IRON_HELMET);
		ItemStack boots = new ItemStack(Items.IRON_BOOTS);
		ItemModifiers.apply(helmet, 10, List.of(new ModifierRoll("reinforced", 2)));
		ItemModifiers.apply(boots, 10, List.of(new ModifierRoll("reinforced", 1)));
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		double base = zombie.getAttributeValue(Attributes.ARMOR);
		zombie.setItemSlot(EquipmentSlot.HEAD, helmet);
		zombie.setItemSlot(EquipmentSlot.FEET, boots);
		helper.succeedWhen(() -> helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), base + 2 + 2 + 2 + 1, Component.literal("iron helmet and boots plus both Reinforced rolls")));
	}
}
