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
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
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
	public void gearScalesWithItemLevel(GameTestHelper helper) {
		var damage = net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE;
		var hand = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
		double perLevel = obujekuto.primordial.core.config.PrimordialConfig.get().levels().weaponDamagePerLevel();
		ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
		obujekuto.primordial.item.GearStats.stamp(sword, 21);
		obujekuto.primordial.item.GearStats.apply(sword, null);
		double scaled = sword.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).compute(damage, 1, hand);
		helper.assertTrue(Math.abs(scaled - 8 * Math.pow(1 + perLevel, 20)) < 1e-6, Component.literal("level 21 netherite sword deals " + scaled));

		var player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 1;
		obujekuto.primordial.item.GearStats.apply(sword, player);
		double tooHigh = sword.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).compute(damage, 1, hand);
		helper.assertValueEqual(tooHigh, 1.0, Component.literal("sword 20 levels above its holder"));

		ItemStack crafted = new ItemStack(Items.IRON_SWORD);
		player.experienceLevel = 7;
		obujekuto.primordial.item.GearStats.stamp(crafted, player.experienceLevel);
		helper.assertValueEqual(obujekuto.primordial.item.GearStats.level(crafted), 7, Component.literal("crafted at level 7"));
		obujekuto.primordial.item.GearStats.stamp(crafted, 30);
		helper.assertValueEqual(obujekuto.primordial.item.GearStats.level(crafted), 7, Component.literal("item level is kept"));

		int offset = obujekuto.primordial.core.config.PrimordialConfig.get().levels().craftedLevelOffset();
		ItemStack picked = new ItemStack(Items.IRON_SWORD);
		player.experienceLevel = 25;
		picked.inventoryTick(helper.getLevel(), player, null);
		helper.assertValueEqual(obujekuto.primordial.item.GearStats.level(picked), 25 - offset, Component.literal("crafted gear below its holder"));
		ItemStack early = new ItemStack(Items.IRON_SWORD);
		player.experienceLevel = 3;
		early.inventoryTick(helper.getLevel(), player, null);
		helper.assertValueEqual(obujekuto.primordial.item.GearStats.level(early), 1, Component.literal("never below level 1"));
		helper.succeed();
	}

	@GameTest
	public void enchantmentBonusesShowInTheItemsOwnSlot(GameTestHelper helper) {
		var armorAttr = net.minecraft.world.entity.ai.attributes.Attributes.ARMOR;
		var CHEST = net.minecraft.world.entity.EquipmentSlot.CHEST;
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		var foreign = new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.Identifier.fromNamespaceAndPath("other", "luck"),
				1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE);
		chestplate.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)
				.withModifierAdded(net.minecraft.world.entity.ai.attributes.Attributes.LUCK, foreign, net.minecraft.world.entity.EquipmentSlotGroup.ANY));
		obujekuto.primordial.item.GearStats.apply(chestplate, null);
		double plain = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).compute(armorAttr, 0, CHEST);
		chestplate.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Primordial.id("reinforced"))), 5);
		obujekuto.primordial.item.GearStats.apply(chestplate, null);
		var modifiers = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double reinforced = obujekuto.primordial.item.ItemEffects.value(chestplate, "reinforced");
		helper.assertTrue(reinforced > 0 && modifiers.compute(armorAttr, 0, CHEST) == plain + reinforced,
				Component.literal("chest armor " + modifiers.compute(armorAttr, 0, CHEST) + ", expected " + plain + " + " + reinforced));
		helper.assertValueEqual(modifiers.compute(armorAttr, 0, net.minecraft.world.entity.EquipmentSlot.MAINHAND), 0.0, Component.literal("armor while held"));
		helper.assertTrue(modifiers.modifiers().stream().anyMatch(entry -> entry.modifier().equals(foreign)), Component.literal("other mods' modifiers stay"));
		helper.succeed();
	}

	@GameTest
	public void armorFollowsTheArmorFile(GameTestHelper helper) {
		ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
		obujekuto.primordial.item.GearStats.apply(chestplate, null);
		var modifiers = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double armor = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		double toughness = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		helper.assertTrue(armor == 4 && toughness == 0.5, Component.literal("iron chestplate " + armor + " armor, " + toughness + " toughness"));

		ItemStack leveled = new ItemStack(Items.IRON_CHESTPLATE);
		obujekuto.primordial.item.GearStats.stamp(leveled, 21);
		obujekuto.primordial.item.GearStats.apply(leveled, null);
		double leveledToughness = leveled.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		helper.assertTrue(leveledToughness == 1.7, Component.literal("level 21 iron chestplate toughness " + leveledToughness + ", 0.5 + 20 × 0.06"));

		ItemStack boots = new ItemStack(Items.GOLDEN_BOOTS);
		obujekuto.primordial.item.GearStats.apply(boots, null);
		helper.assertTrue(boots.getMaxDamage() == 182, Component.literal("golden boots durability " + boots.getMaxDamage()));

		ItemStack netherite = new ItemStack(Items.NETHERITE_HELMET);
		obujekuto.primordial.item.GearStats.apply(netherite, null);
		double knockback = netherite.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE, 0, net.minecraft.world.entity.EquipmentSlot.HEAD);
		helper.assertTrue(knockback > 0, Component.literal("netherite keeps knockback resistance"));

		var zombie = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.ZOMBIE, new net.minecraft.core.BlockPos(1, 2, 1));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		// spawning can hand a zombie random armor or the Armored modifier, so compare with its armor bare
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, ItemStack.EMPTY);
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, ItemStack.EMPTY);
		helper.runAfterDelay(2, () -> {
			double total = zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
			zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
			zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
			helper.runAfterDelay(2, () -> {
				double gear = total - zombie.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
				helper.assertTrue(gear == 1 + 5, Component.literal("zombie gear armor " + gear + " (1 + 5)"));
				helper.succeed();
			});
		});
	}

	@GameTest
	public void villagersAndGolemsFollowNuggets(GameTestHelper helper) {
		var adjust = (java.util.function.UnaryOperator<net.minecraft.world.item.trading.MerchantOffer>) obujekuto.primordial.loot.NuggetEconomy::adjust;
		var buyIron = adjust.apply(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.IRON_INGOT, 4),
				new ItemStack(Items.EMERALD), 12, 10, 0.05f));
		helper.assertTrue(buyIron.getCostA().is(Items.IRON_NUGGET) && buyIron.getCostA().getCount() == 4, Component.literal("smiths buy nuggets: " + buyIron.getCostA()));
		var buyDiamond = adjust.apply(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.DIAMOND, 1),
				new ItemStack(Items.EMERALD), 12, 30, 0.05f));
		helper.assertTrue(buyDiamond.satisfiedBy(DiamondNuggets.nugget(1), ItemStack.EMPTY) && !buyDiamond.satisfiedBy(new ItemStack(Items.FIREWORK_STAR), ItemStack.EMPTY),
				Component.literal("smiths buy Diamond Nuggets only"));
		var ironHelmet = adjust.apply(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 5),
				new ItemStack(Items.IRON_HELMET), 12, 5, 0.2f));
		helper.assertTrue(ironHelmet.getCostA().getCount() == 15, Component.literal("iron helmet costs " + ironHelmet.getCostA().getCount()));
		var diamondChest = adjust.apply(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 16),
				new ItemStack(Items.DIAMOND_CHESTPLATE), 3, 30, 0.2f));
		helper.assertTrue(diamondChest.getCostB().is(Items.DIAMOND) && diamondChest.getCostB().getCount() == 2, Component.literal("diamond chestplate also costs " + diamondChest.getCostB()));

		var golem = helper.spawn(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, new net.minecraft.core.BlockPos(1, 2, 1));
		var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(golem.getLootTable().orElseThrow());
		var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(helper.getLevel())
				.withParameter(LootContextParams.THIS_ENTITY, golem).withParameter(LootContextParams.ORIGIN, golem.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, helper.getLevel().damageSources().generic())
				.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
		var drops = table.getRandomItems(params);
		helper.assertTrue(drops.stream().noneMatch(stack -> stack.is(Items.IRON_INGOT)) && drops.stream().anyMatch(stack -> stack.is(Items.IRON_NUGGET)),
				Component.literal("golem drops " + drops));
		helper.succeed();
	}

	/** Elytra flight needs a survival player, which mock players in a level never are; it is checked by hand. */
	@GameTest
	public void pathsAreFaster(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new net.minecraft.core.BlockPos(1, 1, 1), net.minecraft.world.level.block.Blocks.DIRT_PATH);
		player.snapTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.9375, 1.5)));
		player.setOnGround(true);
		double before = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		obujekuto.primordial.player.Travel.tick(player);
		double after = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		helper.assertTrue(Math.abs(after / before - 1.05) < 1e-6, Component.literal("path speed " + before + " -> " + after));
		helper.succeed();
	}
}
