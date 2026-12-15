package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.Recipe;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.loot.DiamondNuggets;

public class ProgressionGameTest {
	private static ItemStack smelt(GameTestHelper helper, RecipeType<? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> type, ItemStack input) {
		var level = helper.getLevel();
		return level.recipeAccess().getRecipeFor(type, new SingleRecipeInput(input), level).orElseThrow()
				.value().assemble(new SingleRecipeInput(input));
	}

	@GameTest
	public void furnacesGiveOneNugget(GameTestHelper helper) {
		ItemStack iron = smelt(helper, RecipeType.SMELTING, new ItemStack(Items.RAW_IRON));
		helper.assertTrue(iron.is(Items.IRON_NUGGET) && iron.getCount() == 1, Component.literal("furnace raw iron gives " + iron));
		helper.assertTrue(smelt(helper, RecipeType.SMELTING, new ItemStack(Items.NETHER_GOLD_ORE)).is(Items.GOLD_NUGGET), Component.literal("nether gold ore"));
		helper.assertTrue(smelt(helper, RecipeType.SMELTING, new ItemStack(Items.DEEPSLATE_COPPER_ORE)).is(Items.COPPER_NUGGET), Component.literal("copper ore"));
		helper.assertTrue(smelt(helper, RecipeType.BLASTING, new ItemStack(Items.RAW_IRON)).is(Items.IRON_NUGGET), Component.literal("blast furnace raw iron"));
		helper.assertTrue(smelt(helper, RecipeType.SMELTING, new ItemStack(Items.IRON_SWORD)).is(Items.IRON_NUGGET), Component.literal("tools still smelt down"));
		for (var type : java.util.List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
			ItemStack diamond = smelt(helper, type, new ItemStack(Items.DIAMOND_ORE));
			helper.assertTrue(ItemStack.isSameItemSameComponents(diamond, DiamondNuggets.nugget(1)), Component.literal("diamond ore smelts into " + diamond));
		}
		helper.succeed();
	}

	@GameTest
	public void netheriteUpgradeTakesABlock(GameTestHelper helper) {
		helper.setBlock(new net.minecraft.core.BlockPos(1, 1, 1), net.minecraft.world.level.block.Blocks.SMITHING_TABLE);
		var player = helper.makeMockServerPlayerInLevel();
		var menu = new net.minecraft.world.inventory.SmithingMenu(1, player.getInventory(),
				net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1))));
		menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
		menu.getSlot(1).set(new ItemStack(Items.DIAMOND_SWORD));
		menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("an ingot no longer upgrades"));
		menu.getSlot(2).set(new ItemStack(Items.NETHERITE_BLOCK));
		helper.assertTrue(menu.getSlot(3).getItem().is(Items.NETHERITE_SWORD), Component.literal("a block upgrades: " + menu.getSlot(3).getItem()));
		helper.succeed();
	}

	@GameTest
	public void chainmailFromIronNuggets(GameTestHelper helper) {
		ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, Primordial.id("chainmail_chestplate"));
		helper.assertTrue(helper.getLevel().recipeAccess().byKey(key).isPresent(), Component.literal("chainmail chestplate recipe"));
		helper.succeed();
	}

	@GameTest
	public void deeperMobsRollHigherInTheZoneRange(GameTestHelper helper) {
		var level = helper.getLevel();
		RandomSource random = RandomSource.create(1);
		double surface = 0;
		double bottom = 0;
		for (int i = 0; i < 1000; i++) {
			surface += MobLevels.depthShare(level, level.getSeaLevel() + 10, random);
			bottom += MobLevels.depthShare(level, level.getMinY(), random);
		}
		helper.assertTrue(surface / 1000 < 0.1, Component.literal("surface average share " + surface / 1000));
		helper.assertTrue(bottom / 1000 > 0.9, Component.literal("bottom average share " + bottom / 1000));
		helper.succeed();
	}

	@GameTest
	public void armorFollowsTheArmorFile(GameTestHelper helper) {
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		obujekuto.primordial.item.ArmorStats.apply(chestplate);
		var modifiers = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double armor = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		double toughness = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		helper.assertTrue(armor == 4 && toughness == 0.5, Component.literal("iron chestplate " + armor + " armor, " + toughness + " toughness"));

		ItemStack boots = new ItemStack(Items.GOLDEN_BOOTS);
		obujekuto.primordial.item.ArmorStats.apply(boots);
		helper.assertTrue(boots.getMaxDamage() == 182, Component.literal("golden boots durability " + boots.getMaxDamage()));

		ItemStack netherite = new ItemStack(Items.NETHERITE_HELMET);
		obujekuto.primordial.item.ArmorStats.apply(netherite);
		double knockback = netherite.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0, net.minecraft.world.entity.EquipmentSlot.HEAD);
		helper.assertTrue(knockback > 0, Component.literal("netherite keeps knockback resistance"));

		var zombie = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 2, 1));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		helper.runAfterDelay(2, () -> {
			double total = zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
			helper.assertTrue(total == 2 + 1 + 5, Component.literal("zombie armor " + total + " (2 natural + 1 + 5)"));
			helper.succeed();
		});
	}
}
