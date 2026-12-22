package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

public class BrokenItemGameTest {
	private static ItemStack brokenAfterOneHit(GameTestHelper helper, ItemStack stack) {
		stack.setDamageValue(stack.getMaxDamage() - 1);
		stack.hurtAndBreak(1, helper.getLevel(), null, item -> helper.fail("break callback ran"));
		return stack;
	}

	@GameTest
	public void wornOutItemsBreakInsteadOfVanishing(GameTestHelper helper) {
		ItemStack pickaxe = brokenAfterOneHit(helper, new ItemStack(Items.IRON_PICKAXE));
		helper.assertFalse(pickaxe.isEmpty(), Component.literal("pickaxe kept"));
		helper.assertTrue(pickaxe.isBroken(), Component.literal("pickaxe Broken"));
		helper.assertTrue(pickaxe.getHoverName().getString().startsWith("[Broken] "), Component.literal("[Broken] name tag"));
		helper.assertTrue(pickaxe.has(DataComponents.LORE), Component.literal("Broken lore"));
		helper.assertValueEqual(pickaxe.getDestroySpeed(Blocks.STONE.defaultBlockState()), 1f, Component.literal("mines like a bare hand"));
		helper.assertFalse(pickaxe.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()), Component.literal("no stone drops"));

		pickaxe.setDamageValue(0);
		helper.assertTrue(pickaxe.getComponentsPatch().isEmpty(), Component.literal("repair restores the plain item, was " + pickaxe.getComponentsPatch()));
		helper.succeed();
	}

	@GameTest
	public void brokenShieldsCantBlock(GameTestHelper helper) {
		ItemStack shield = brokenAfterOneHit(helper, new ItemStack(Items.SHIELD));
		helper.assertFalse(shield.has(DataComponents.BLOCKS_ATTACKS), Component.literal("Broken shield blocks"));
		shield.setDamageValue(0);
		helper.assertTrue(shield.has(DataComponents.BLOCKS_ATTACKS), Component.literal("repaired shield blocks"));
		helper.succeed();
	}

	@GameTest
	public void renamedItemsKeepTheirName(GameTestHelper helper) {
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		sword.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
		brokenAfterOneHit(helper, sword);
		helper.assertValueEqual(sword.getHoverName().getString(), "[Broken] Bob", Component.literal("Broken name"));
		sword.setDamageValue(10);
		helper.assertValueEqual(sword.getHoverName().getString(), "Bob", Component.literal("repaired name"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void brokenArmorGivesNoArmor(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		double base = zombie.getArmorValue();
		zombie.setItemSlot(EquipmentSlot.CHEST, brokenAfterOneHit(helper, new ItemStack(Items.DIAMOND_CHESTPLATE)));
		helper.runAfterDelay(2, () -> {
			helper.assertValueEqual((double) zombie.getArmorValue(), base, Component.literal("armor from a Broken chestplate"));
			zombie.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(0);
			helper.runAfterDelay(2, () -> {
				helper.assertValueEqual((double) zombie.getArmorValue(), base + 8, Component.literal("armor after repair"));
				helper.succeed();
			});
		});
	}

	@GameTest
	public void brokenBowsCantShoot(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().add(new ItemStack(Items.ARROW, 8));
		player.setItemInHand(InteractionHand.MAIN_HAND, brokenAfterOneHit(helper, new ItemStack(Items.BOW)));
		helper.assertValueEqual(player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND), InteractionResult.FAIL, Component.literal("Broken bow use"));
		player.setItemInHand(InteractionHand.MAIN_HAND, brokenAfterOneHit(helper, new ItemStack(Items.CROSSBOW)));
		helper.assertValueEqual(player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND), InteractionResult.FAIL, Component.literal("Broken crossbow use"));
		helper.succeed();
	}

	@GameTest
	public void brokenToolsDoNothingOnARightClick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		BlockPos pos = new BlockPos(1, 1, 1);
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(pos)).add(0, 0.5, 0),
				net.minecraft.core.Direction.UP, helper.absolutePos(pos), false);
		for (var use : java.util.Map.of(Items.IRON_SHOVEL, Blocks.GRASS_BLOCK, Items.IRON_HOE, Blocks.DIRT, Items.IRON_AXE, Blocks.OAK_LOG,
				Items.FLINT_AND_STEEL, Blocks.STONE, Items.SHEARS, Blocks.PUMPKIN).entrySet()) {
			for (boolean broken : new boolean[] {true, false}) {
				helper.setBlock(pos.above(), Blocks.AIR);
				helper.setBlock(pos, use.getValue());
				ItemStack tool = broken ? brokenAfterOneHit(helper, new ItemStack(use.getKey())) : new ItemStack(use.getKey());
				player.setItemInHand(InteractionHand.MAIN_HAND, tool);
				if (net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS) {
					player.gameMode.useItemOn(player, helper.getLevel(), tool, InteractionHand.MAIN_HAND, hit);
				}
				boolean unchanged = helper.getBlockState(pos).is(use.getValue()) && helper.getBlockState(pos.above()).isAir();
				helper.assertValueEqual(unchanged, broken, Component.literal((broken ? "Broken " : "working ") + use.getKey() + " leaves the block alone"));
			}
		}
		helper.succeed();
	}

	@GameTest
	public void brokenShearsDontShear(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var sheep = helper.spawn(EntityTypes.SHEEP, new BlockPos(1, 1, 1));
		player.setItemInHand(InteractionHand.MAIN_HAND, brokenAfterOneHit(helper, new ItemStack(Items.SHEARS)));
		helper.assertValueEqual(net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, sheep, null),
				InteractionResult.FAIL, Component.literal("Broken shears on a sheep"));
		helper.succeed();
	}

	@GameTest
	public void grindstoneRefusesBrokenItems(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, Blocks.GRINDSTONE);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		GrindstoneMenu menu = new GrindstoneMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(pos)));
		menu.getSlot(1).set(new ItemStack(Items.IRON_SWORD));
		menu.getSlot(0).set(brokenAfterOneHit(helper, new ItemStack(Items.IRON_SWORD)));
		helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), Component.literal("no grindstone result"));
		menu.getSlot(0).set(new ItemStack(Items.IRON_SWORD));
		helper.assertFalse(menu.getSlot(2).getItem().isEmpty(), Component.literal("two working swords combine"));
		helper.succeed();
	}

	@GameTest
	public void smallMetalGearSmeltsIntoNuggets(GameTestHelper helper) {
		for (var tool : java.util.Map.of(Items.SHEARS, Items.IRON_NUGGET, Items.FLINT_AND_STEEL, Items.IRON_NUGGET, Items.BRUSH, Items.COPPER_NUGGET,
				Items.SHIELD, Items.IRON_NUGGET, Items.CROSSBOW, Items.IRON_NUGGET).entrySet()) {
			for (ItemStack stack : new ItemStack[] {new ItemStack(tool.getKey()), brokenAfterOneHit(helper, new ItemStack(tool.getKey()))}) {
				var input = new net.minecraft.world.item.crafting.SingleRecipeInput(stack);
				ItemStack smelted = helper.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
				ItemStack blasted = helper.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.BLASTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
				helper.assertTrue(smelted.is(tool.getValue()) && blasted.is(tool.getValue()), Component.literal(stack.getHoverName().getString() + " gives " + smelted + ", " + blasted));
			}
		}
		helper.succeed();
	}
}
