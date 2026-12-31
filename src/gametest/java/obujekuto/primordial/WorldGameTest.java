package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.world.ShearedPlants;

public class WorldGameTest {
	private static ItemStack recipeResult(GameTestHelper helper, Identifier id) {
		Recipe<?> recipe = helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, id)).orElseThrow().value();
		return recipe.display().getFirst().result().resolveForFirstStack(net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(helper.getLevel()));
	}

	@GameTest
	public void recipesGiveMore(GameTestHelper helper) {
		helper.assertTrue(recipeResult(helper, Identifier.withDefaultNamespace("oak_stairs")).getCount() == 6, Component.literal("6 stairs"));
		helper.assertTrue(recipeResult(helper, Identifier.withDefaultNamespace("oak_wood")).getCount() == 4, Component.literal("4 wood"));
		for (String id : new String[] {"oak_planks_from_stonecutting", "oak_stairs_from_stonecutting", "string_from_wool", "ice_from_packed_ice",
				"quartz_from_quartz_block", "leather_from_smelting_rotten_flesh", "dye_red_concrete_powder"}) {
			helper.assertTrue(helper.getLevel().recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, Primordial.id(id))).isPresent(),
					Component.literal(id));
		}
		helper.succeed();
	}

	@GameTest
	public void soupsStackToSixteen(GameTestHelper helper) {
		for (var soup : new net.minecraft.world.item.Item[] {Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.SUSPICIOUS_STEW}) {
			helper.assertValueEqual(new ItemStack(soup).getMaxStackSize(), 16, Component.literal(soup + " stack"));
		}
		helper.assertFalse(new ItemStack(Items.MUSHROOM_STEW).getComponentsPatch().isEmpty(), Component.literal("vanilla clients are told"));
		helper.assertValueEqual(recipeResult(helper, Identifier.withDefaultNamespace("mushroom_stew")).getMaxStackSize(), 16, Component.literal("crafted"));
		var player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		for (int i = 0; i < 17; i++) {
			player.getInventory().add(new ItemStack(Items.MUSHROOM_STEW));
		}
		helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 16, Component.literal("first slot"));
		helper.assertValueEqual(player.getInventory().getItem(1).getCount(), 1, Component.literal("second slot"));
		player.getInventory().setItem(0, player.getInventory().getItem(0).finishUsingItem(helper.getLevel(), player));
		helper.assertValueEqual(player.getInventory().getItem(0).getCount(), 15, Component.literal("one eaten"));
		helper.assertValueEqual(player.getInventory().countItem(Items.BOWL), 1, Component.literal("bowl back"));
		helper.succeed();
	}

	@GameTest
	public void moreThingsCompost(GameTestHelper helper) {
		for (var item : new net.minecraft.world.item.Item[] {Items.ROTTEN_FLESH, Items.COOKED_BEEF, Items.EGG, Items.POISONOUS_POTATO, Items.COD}) {
			helper.assertTrue(new ItemStack(item).has(DataComponents.COMPOSTABLE), Component.literal(item + " compostable"));
		}
		helper.succeed();
	}

	@GameTest
	public void rightClickHarvestNeedsAHoe(GameTestHelper helper) {
		BlockPos farmland = new BlockPos(1, 1, 1);
		helper.setBlock(farmland, Blocks.FARMLAND);
		BlockPos crop = farmland.above();
		helper.setBlock(crop, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		var player = helper.makeMockServerPlayerInLevel();
		BlockPos abs = helper.absolutePos(crop);
		var hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
		player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
		helper.assertBlockProperty(crop, CropBlock.AGE, 7);
		ItemStack hoe = new ItemStack(Items.IRON_HOE);
		player.setItemInHand(InteractionHand.MAIN_HAND, hoe);
		player.gameMode.useItemOn(player, helper.getLevel(), hoe, InteractionHand.MAIN_HAND, hit);
		helper.assertBlockState(crop, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0, state -> Component.literal("replanted: " + state));
		helper.assertItemEntityPresent(Items.WHEAT);
		helper.succeed();
	}

	@GameTest
	public void doubleDoorsOpenTogether(GameTestHelper helper) {
		BlockPos left = new BlockPos(1, 1, 1);
		BlockPos right = new BlockPos(2, 1, 1);
		var door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
		for (var pair : new Object[][] {{left, DoorHingeSide.LEFT}, {right, DoorHingeSide.RIGHT}}) {
			BlockPos pos = (BlockPos) pair[0];
			helper.setBlock(pos.below(), Blocks.STONE);
			helper.setBlock(pos, door.setValue(DoorBlock.HINGE, (DoorHingeSide) pair[1]));
			helper.setBlock(pos.above(), door.setValue(DoorBlock.HINGE, (DoorHingeSide) pair[1]).setValue(DoorBlock.HALF,
					net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		}
		Player player = helper.makeMockServerPlayerInLevel();
		helper.useBlock(left, player);
		helper.assertBlockProperty(right, DoorBlock.OPEN, true);
		helper.succeed();
	}

	@GameTest
	public void berryBushesDontHurtMobs(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		var bush = Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3);
		var pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, pos);
		// bushes only hurt what moves
		pig.xOld = pig.getX() - 1;
		bush.entityInside(helper.getLevel(), helper.absolutePos(pos), pig, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
		helper.assertValueEqual(pig.getHealth(), pig.getMaxHealth(), Component.literal("health"));
		helper.succeed();
	}

	@GameTest
	public void berryBushesDontHurtPlayers(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(pos, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3));
		var player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.snapTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
		float health = player.getHealth();
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(player.getHealth() == health, Component.literal("hurt by bush: " + health + " -> " + player.getHealth()));
			helper.succeed();
		});
	}

	private static void shear(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
		BlockPos abs = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
	}

	private static void randomTicks(GameTestHelper helper, BlockPos pos) {
		for (int i = 0; i < 500; i++) {
			helper.getLevel().getBlockState(helper.absolutePos(pos)).randomTick(helper.getLevel(), helper.absolutePos(pos), helper.getLevel().getRandom());
		}
	}

	@GameTest
	public void shearsStopPlants(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ItemStack shears = new ItemStack(Items.SHEARS);
		player.setItemInHand(InteractionHand.MAIN_HAND, shears);
		// nether wart grows in any light and season
		BlockPos wart = new BlockPos(1, 2, 1);
		helper.setBlock(wart.below(), Blocks.SOUL_SAND);
		helper.setBlock(wart, Blocks.NETHER_WART);
		shear(helper, player, wart);
		randomTicks(helper, wart);
		helper.assertBlockProperty(wart, NetherWartBlock.AGE, 0);
		// a new plant in the same place grows again
		helper.setBlock(wart, Blocks.AIR);
		helper.setBlock(wart, Blocks.NETHER_WART);
		randomTicks(helper, wart);
		helper.assertBlockProperty(wart, NetherWartBlock.AGE, 3);

		for (Block plant : new Block[] {Blocks.WHEAT, Blocks.OAK_SAPLING, Blocks.MELON_STEM, Blocks.BAMBOO_SAPLING, Blocks.SWEET_BERRY_BUSH}) {
			BlockPos pos = new BlockPos(4, 2, 1);
			helper.setBlock(pos.below(), plant == Blocks.WHEAT || plant == Blocks.MELON_STEM ? Blocks.FARMLAND : Blocks.DIRT);
			helper.setBlock(pos, plant);
			shear(helper, player, pos);
			helper.assertTrue(ShearedPlants.isStopped(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos)), Component.literal(plant + " stopped"));
			helper.setBlock(pos, Blocks.AIR);
			helper.assertFalse(ShearedPlants.isStopped(helper.getLevel(), helper.absolutePos(pos), plant.defaultBlockState()), Component.literal(plant + " forgotten"));
		}
		helper.succeed();
	}

	@GameTest
	public void shearsStopBambooAndVines(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
		BlockPos bamboo = new BlockPos(1, 2, 1);
		helper.setBlock(bamboo.below(), Blocks.DIRT);
		for (int i = 0; i < 3; i++) {
			helper.setBlock(bamboo.above(i), Blocks.BAMBOO);
		}
		shear(helper, player, bamboo);
		helper.assertBlockProperty(bamboo.above(2), BambooStalkBlock.STAGE, BambooStalkBlock.STAGE_DONE_GROWING);

		BlockPos vine = new BlockPos(4, 2, 1);
		var hanging = Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true);
		for (int i = 2; i >= 0; i--) {
			helper.setBlock(vine.above(i).north(), Blocks.STONE);
			helper.setBlock(vine.above(i), hanging);
		}
		shear(helper, player, vine.above(2));
		for (int i = 0; i < 3; i++) {
			helper.assertTrue(ShearedPlants.isStopped(helper.getLevel(), helper.absolutePos(vine.above(i)), hanging), Component.literal("vine " + i + " stopped"));
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void cauldronsSoakPowderAndDirt(GameTestHelper helper) {
		BlockPos water = new BlockPos(1, 1, 1);
		BlockPos empty = new BlockPos(4, 1, 1);
		helper.setBlock(water, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 1));
		helper.setBlock(empty, Blocks.CAULDRON);
		var powder = helper.spawnItem(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("red_concrete_powder")), new Vec3(1.5, 2.2, 1.5));
		powder.getItem().setCount(64);
		var dirt = helper.spawnItem(Items.DIRT, new Vec3(1.5, 2.2, 1.5));
		var dry = helper.spawnItem(Items.DIRT, new Vec3(4.5, 2.2, 1.5));
		for (var item : new net.minecraft.world.entity.item.ItemEntity[] {powder, dirt, dry}) {
			item.setDeltaMovement(Vec3.ZERO);
		}
		helper.runAfterDelay(30, () -> {
			helper.assertValueEqual(powder.getItem().typeHolder().getRegisteredName(), "minecraft:red_concrete", Component.literal("powder"));
			helper.assertValueEqual(powder.getItem().getCount(), 64, Component.literal("whole stack"));
			helper.assertTrue(dirt.getItem().is(Items.MUD), Component.literal("mud: " + dirt.getItem()));
			helper.assertTrue(dry.getItem().is(Items.DIRT), Component.literal("no water, no mud"));
			helper.assertBlockProperty(water, LayeredCauldronBlock.LEVEL, 1);
			helper.succeed();
		});
	}
}
