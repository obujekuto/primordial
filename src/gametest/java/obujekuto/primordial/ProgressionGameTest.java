package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.Recipe;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.loot.DiamondNuggets;
import obujekuto.primordial.rarity.Rarity;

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
		var table = helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
		helper.assertValueEqual(helper.getLevel().getBlockState(table).getMenuProvider(helper.getLevel(), table).getDisplayName().getString(), "Upgrade: Netherite Block", Component.literal("title"));
		var menu = new net.minecraft.world.inventory.SmithingMenu(1, player.getInventory(),
				net.minecraft.world.inventory.ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1))));
		menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
		menu.getSlot(1).set(new ItemStack(Items.DIAMOND_SWORD));
		menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("an ingot no longer upgrades"));
		menu.getSlot(2).set(new ItemStack(Items.NETHERITE_BLOCK));
		helper.assertTrue(menu.getSlot(3).getItem().is(Items.NETHERITE_SWORD), Component.literal("a block upgrades: " + menu.getSlot(3).getItem()));
		ItemStack rare = new ItemStack(Items.DIAMOND_SWORD);
		ItemModifiers.enchant(rare, Rarity.RARE, helper.getLevel().registryAccess(), new java.util.Random(1));
		menu.getSlot(1).set(rare);
		ItemStack upgraded = menu.getSlot(3).getItem();
		helper.assertTrue(upgraded.getHoverName().getString().equals("Netherite Sword"), Component.literal("the upgrade is named " + upgraded.getHoverName().getString()));
		helper.succeed();
	}

	@GameTest
	public void nineDiamondNuggetsCraftADiamond(GameTestHelper helper) {
		var level = helper.getLevel();
		var nuggets = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.Collections.nCopies(9, DiamondNuggets.nugget(1)));
		ItemStack result = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, nuggets, level).orElseThrow().value().assemble(nuggets);
		helper.assertTrue(result.is(Items.DIAMOND) && result.getCount() == 1, Component.literal("nine nuggets give " + result));
		var stars = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.Collections.nCopies(9, new ItemStack(Items.FIREWORK_STAR)));
		helper.assertTrue(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, stars, level).isEmpty(), Component.literal("plain firework stars craft nothing"));
		helper.succeed();
	}

	@GameTest
	public void aDiamondCraftsBackIntoNuggets(GameTestHelper helper) {
		var level = helper.getLevel();
		var diamond = net.minecraft.world.item.crafting.CraftingInput.of(1, 1, java.util.List.of(new ItemStack(Items.DIAMOND)));
		ItemStack result = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, diamond, level).orElseThrow().value().assemble(diamond);
		helper.assertTrue(result.getCount() == 9 && ItemStack.isSameItemSameComponents(result, DiamondNuggets.nugget(9)), Component.literal("a diamond gives " + result));
		// an inventory redraws stacks, which must still craft and stack
		result.inventoryTick(level, helper.makeMockServerPlayerInLevel(), null);
		helper.assertTrue(ItemStack.isSameItemSameComponents(result, DiamondNuggets.nugget(9)), Component.literal("nuggets carried around: " + result.getComponentsPatch()));
		helper.succeed();
	}

	@GameTest
	public void everyRecipeReachesTheRecipeBook(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var unlocked = server.getAdvancements().getAllAdvancements().stream()
				.flatMap(holder -> holder.value().rewards().recipes().stream()).collect(java.util.stream.Collectors.toSet());
		var missing = server.getRecipeManager().getRecipes().stream()
				.filter(recipe -> recipe.id().identifier().getNamespace().equals(Primordial.MOD_ID) && recipe.value().getType() != RecipeType.STONECUTTING)
				.map(recipe -> recipe.id().identifier()).filter(id -> !unlocked.contains(ResourceKey.create(Registries.RECIPE, id))).toList();
		helper.assertTrue(missing.isEmpty(), Component.literal("no advancement unlocks " + missing));

		var player = helper.makeMockServerPlayerInLevel();
		player.getInventory().add(DiamondNuggets.nugget(1));
		player.inventoryMenu.broadcastChanges();
		helper.assertTrue(player.getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, Primordial.id("diamond_from_nuggets"))),
				Component.literal("a Diamond Nugget unlocks the diamond recipe"));
		helper.succeed();
	}

	@GameTest
	public void furnaceRecipeBookShowsNuggets(GameTestHelper helper) {
		var shown = new java.util.ArrayList<ItemStack>();
		for (String id : new String[] {"iron_ingot_from_smelting_raw_iron", "diamond_from_smelting_diamond_ore"}) {
			helper.getLevel().getServer().getRecipeManager().listDisplaysForRecipe(
					ResourceKey.create(Registries.RECIPE, net.minecraft.resources.Identifier.withDefaultNamespace(id)),
					entry -> shown.add(entry.display().result().resolveForFirstStack(
							net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(helper.getLevel()))));
		}
		helper.assertTrue(shown.size() == 2 && shown.get(0).is(Items.IRON_NUGGET) && DiamondNuggets.is(shown.get(1)), Component.literal("shown: " + shown));
		helper.succeed();
	}

	@GameTest
	public void chainmailFromIronNuggets(GameTestHelper helper) {
		ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, Primordial.id("chainmail_chestplate"));
		helper.assertTrue(helper.getLevel().recipeAccess().byKey(key).isPresent(), Component.literal("chainmail chestplate recipe"));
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
		obujekuto.primordial.item.GearStats.apply(chestplate);
		double plain = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).compute(armorAttr, 0, CHEST);
		chestplate.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
				.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Primordial.id("reinforced"))), 5);
		obujekuto.primordial.item.GearStats.apply(chestplate);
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
		obujekuto.primordial.item.GearStats.apply(chestplate);
		var modifiers = chestplate.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS);
		double armor = modifiers.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 0, net.minecraft.world.entity.EquipmentSlot.CHEST);
		helper.assertValueEqual(armor, 5.0, Component.literal("iron chestplate armor, vanilla 6"));

		ItemStack boots = new ItemStack(Items.GOLDEN_BOOTS);
		obujekuto.primordial.item.GearStats.apply(boots);
		helper.assertTrue(boots.getMaxDamage() == 91, Component.literal("golden boots durability " + boots.getMaxDamage()));

		ItemStack netherite = new ItemStack(Items.NETHERITE_HELMET);
		obujekuto.primordial.item.GearStats.apply(netherite);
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
				helper.assertTrue(gear == 1 + 7, Component.literal("zombie gear armor " + gear + " (1 + 7)"));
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

	@GameTest
	public void sprintingAddsNothingToElytraFlight(GameTestHelper helper) {
		// mock players in a level always count as creative
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "flier"));
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		float speed = (float) obujekuto.primordial.core.config.PrimordialConfig.get().player().elytraFlightSpeed();
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertTrue(player.getAbilities().mayfly, Component.literal("an elytra lets a survival player fly"));
		player.getAbilities().flying = true;
		player.setSprinting(true);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), speed / 2, Component.literal("speed the client doubles while sprinting"));
		player.setSprinting(false);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), speed, Component.literal("speed without sprinting"));
		helper.succeed();
	}

	@GameTest
	public void onlySurvivalElytraFlightIsSlow(GameTestHelper helper) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "switcher"));
		float slow = (float) obujekuto.primordial.core.config.PrimordialConfig.get().player().elytraFlightSpeed();
		var elytra = new ItemStack(Items.ELYTRA);
		var chest = net.minecraft.world.entity.EquipmentSlot.CHEST;
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.setItemSlot(chest, elytra);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), slow, Component.literal("survival with an elytra"));
		player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		player.getAbilities().flying = true;
		player.setSprinting(true);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), 0.05f, Component.literal("creative with an elytra"));
		helper.assertTrue(player.getAbilities().mayfly && player.getAbilities().flying && player.isSprinting(), Component.literal("creative keeps flying and sprinting"));
		// a slowed speed saved with the player, no elytra worn
		player.setItemSlot(chest, ItemStack.EMPTY);
		player.getAbilities().setFlyingSpeed(slow);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), 0.05f, Component.literal("creative rejoining with a slowed speed"));
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.setItemSlot(chest, elytra);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertValueEqual(player.getAbilities().getFlyingSpeed(), slow, Component.literal("back in survival"));
		player.setItemSlot(chest, ItemStack.EMPTY);
		obujekuto.primordial.player.Travel.tick(player);
		helper.assertTrue(player.getAbilities().getFlyingSpeed() == 0.05f && !player.getAbilities().mayfly, Component.literal("elytra taken off"));
		helper.succeed();
	}

	@GameTest
	public void pathsAreFaster(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new net.minecraft.core.BlockPos(1, 1, 1), net.minecraft.world.level.block.Blocks.DIRT_PATH);
		player.snapTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.9375, 1.5)));
		player.setOnGround(true);
		double before = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		obujekuto.primordial.player.Travel.tick(player);
		double after = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		helper.assertTrue(Math.abs(after / before - 1.1) < 1e-6, Component.literal("path speed " + before + " -> " + after));
		helper.succeed();
	}
}
