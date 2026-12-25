package obujekuto.primordial;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.item.ToolEffects;
import obujekuto.primordial.world.WorldTweaks;

/** Pickaxe, shovel and hoe enchantments. */
public class ToolEnchantmentGameTest {
	private static ServerPlayer player(GameTestHelper helper, ItemStack tool) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, tool);
		player.setPos(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
		return player;
	}

	private static ItemStack certain(GameTestHelper helper, Item item, String id) {
		return TestItems.enchanted(helper, item, TestItems.certain(id), id);
	}

	private static void rightClickTop(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
		BlockPos abs = helper.absolutePos(pos);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
	}

	private static void fill(GameTestHelper helper, int y, int size, Block block) {
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				helper.setBlock(new BlockPos(x, y, z), block);
			}
		}
	}

	private static int count(GameTestHelper helper, int y, int size, Block block) {
		int count = 0;
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				count += helper.getBlockState(new BlockPos(x, y, z)).is(block) ? 1 : 0;
			}
		}
		return count;
	}

	@GameTest
	public void tunnelingBreaksTheBlockBelowButNotBelowTheFeet(GameTestHelper helper) {
		ServerPlayer player = player(helper, certain(helper, Items.IRON_PICKAXE, "tunneling"));
		for (int y = 0; y < 3; y++) {
			helper.setBlock(new BlockPos(2, y, 1), Blocks.STONE);
		}
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 1)));
		helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 1, 1));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 0, 1));
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.STONE);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 1)));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 0, 1));
		helper.setBlock(new BlockPos(2, 1, 1), Blocks.STONE);
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.STONE);
		// in the air, or on a slab: part of the lower block is below the feet
		player.setPos(player.position().add(0, 0.4, 0));
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(2, 2, 1)));
		helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 1));
		helper.succeed();
	}


	@GameTest
	public void invigoratingHealsForOres(GameTestHelper helper) {
		ItemStack pickaxe = TestItems.enchanted(helper, Items.IRON_PICKAXE, 10, "invigorating");
		ServerPlayer player = player(helper, pickaxe);
		player.setHealth(5);
		BlockPos ore = new BlockPos(3, 1, 3);
		for (Block block : List.of(Blocks.STONE, Blocks.IRON_ORE)) {
			helper.setBlock(ore, block);
			player.gameMode.destroyBlock(helper.absolutePos(ore));
		}
		helper.assertValueEqual(player.getHealth(), 7f, "one heart for the ore, none for stone");
		pickaxe.enchant(TestItems.enchantment(helper, "silk_touch"), 10);
		helper.setBlock(ore, Blocks.IRON_ORE);
		player.gameMode.destroyBlock(helper.absolutePos(ore));
		helper.assertValueEqual(player.getHealth(), 7f, "none with Silk Touch");
		helper.succeed();
	}

	@GameTest
	public void resonantHearsGemsWithinItsRange(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		for (Block block : List.of(Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.LAPIS_ORE)) {
			helper.setBlock(new BlockPos(5, 1, 1), block);
			helper.assertTrue(ToolEffects.gemNearby(helper.getLevel(), pos, 4), block + " 4 blocks away");
			helper.assertFalse(ToolEffects.gemNearby(helper.getLevel(), pos, 3), block + " out of reach at 3");
		}
		helper.setBlock(new BlockPos(5, 1, 1), Blocks.ANCIENT_DEBRIS);
		helper.assertFalse(ToolEffects.gemNearby(helper.getLevel(), pos, 4), "ancient debris");
		helper.succeed();
	}


	@GameTest
	public void enrichingDoublesOreXp(GameTestHelper helper) {
		ItemStack pickaxe = TestItems.enchanted(helper, Items.IRON_PICKAXE, 10, "enriching");
		helper.assertValueEqual(EnchantmentHelper.processBlockExperience(helper.getLevel(), pickaxe, 5), 10, "XP at rank X");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aerialTakesAwayTheSlowdownInTheAir(GameTestHelper helper) {
		for (Item item : List.of(Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE)) {
			helper.assertTrue(new ItemStack(item).canBeEnchantedWith(TestItems.enchantment(helper, "aerial"),
					net.fabricmc.fabric.api.item.v1.EnchantingContext.ACCEPTABLE), "Aerial on " + item);
		}
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_AXE, 10, "aerial"));
		double base = player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED);
		player.setOnGround(false);
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) / 5 - base * 0.6) < 1e-6, "half the slowdown at rank X");
			// a rank past the top on the elytra: still no faster than on the ground
			player.setItemSlot(EquipmentSlot.CHEST, TestItems.enchanted(helper, Items.ELYTRA, 12, "aerial"));
			helper.runAfterDelay(2, () -> {
				helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED) / 5 - base) < 1e-6, "ground speed with an elytra");
				player.setOnGround(true);
				helper.runAfterDelay(2, () -> {
					helper.assertValueEqual(player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED), base, "on the ground");
					helper.succeed();
				});
			});
		});
	}


	@GameTest(maxTicks = 60)
	public void magneticToolsPullItems(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_SHOVEL, 10, "magnetic"));
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX() + 4, player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE));
		helper.getLevel().addFreshEntity(item);
		double start = item.distanceTo(player);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(item.isRemoved() || item.distanceTo(player) < start - 1, "item pulled, distance " + item.distanceTo(player));
			helper.succeed();
		});
	}

	@GameTest
	public void excavatingTakesTheColumn(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_SHOVEL, 10, "excavating"));
		for (int y = 0; y < 5; y++) {
			helper.setBlock(new BlockPos(3, y, 3), Blocks.CLAY);
		}
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
		for (int y = 1; y < 5; y++) {
			helper.assertBlockPresent(Blocks.AIR, new BlockPos(3, y, 3));
		}
		helper.assertBlockPresent(Blocks.CLAY, new BlockPos(3, 0, 3));
		helper.succeed();
	}

	@GameTest
	public void gatheringPicksUpWhatItMines(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_SHOVEL, 10, "excavating", "gathering"));
		for (int y = 1; y < 5; y++) {
			helper.setBlock(new BlockPos(3, y, 3), Blocks.DIRT);
		}
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
		helper.assertValueEqual(player.getInventory().countItem(Items.DIRT), 4, "the whole column");
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.OAK_LOG);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
		helper.assertValueEqual(player.getInventory().countItem(Items.OAK_LOG), 0, "a shovel isn't for logs");
		for (int slot = 0; slot < 36; slot++) {
			if (player.getInventory().getItem(slot).isEmpty()) {
				player.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
			}
		}
		player.getInventory().setItem(player.getInventory().findSlotMatchingItem(new ItemStack(Items.DIRT)), new ItemStack(Items.DIRT, 64));
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
		helper.assertItemEntityPresent(Items.DIRT);
		helper.succeed();
	}

	@GameTest
	public void gatheringWorksWithSmelting(GameTestHelper helper) {
		ItemStack pickaxe = certain(helper, Items.IRON_PICKAXE, "smelting");
		pickaxe.enchant(TestItems.enchantment(helper, "gathering"), 10);
		ServerPlayer player = player(helper, pickaxe);
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.COBBLESTONE);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 1, 3)));
		helper.assertValueEqual(player.getInventory().countItem(Items.STONE), 1, "smelted, then picked up");
		helper.succeed();
	}

	@GameTest
	public void trailblazingMakesMorePath(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_SHOVEL, 10, "trailblazing"));
		fill(helper, 1, 7, Blocks.GRASS_BLOCK);
		rightClickTop(helper, player, new BlockPos(3, 1, 3));
		helper.assertValueEqual(count(helper, 1, 7, Blocks.DIRT_PATH), 21, "the block clicked and 20 more");
		helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 21, "durability used");
		helper.succeed();
	}

	/** Finds over many blocks: the find's chance at rank X is small. */
	private static List<ItemStack> finds(GameTestHelper helper, Item tool, String id, Block block, int blocks) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, tool, 10, id));
		List<ItemStack> found = new ArrayList<>();
		for (int i = 0; i < blocks; i++) {
			ToolEffects.finds(found, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), block.defaultBlockState(), player, player.getMainHandItem());
		}
		return found;
	}

	@GameTest
	public void unearthingFindsArchaeologyLoot(GameTestHelper helper) {
		for (Block block : List.of(Blocks.GRAVEL, Blocks.SAND, Blocks.DIRT)) {
			int found = finds(helper, Items.IRON_SHOVEL, "unearthing", block, 8000).size();
			helper.assertTrue(found >= 90 && found <= 240, "about 160 finds in 8000 " + block + ": " + found);
		}
		helper.succeed();
	}

	@GameTest
	public void foragingFindsFood(GameTestHelper helper) {
		List<ItemStack> fruit = finds(helper, Items.IRON_HOE, "foraging", Blocks.OAK_LEAVES, 1000);
		helper.assertTrue(fruit.size() >= 15 && fruit.stream().anyMatch(stack -> stack.is(Items.APPLE)), "fruit in leaves: " + fruit.size());
		List<ItemStack> vegetables = finds(helper, Items.IRON_HOE, "foraging", Blocks.SHORT_GRASS, 1000);
		helper.assertTrue(vegetables.size() >= 15 && vegetables.stream().anyMatch(stack -> stack.is(Items.CARROT)), "vegetables in grass: " + vegetables.size());
		helper.succeed();
	}

	@GameTest
	public void pruningClearsLeaves(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_HOE, 10, "pruning"));
		fill(helper, 3, 7, Blocks.OAK_LEAVES);
		player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(3, 3, 3)));
		helper.assertValueEqual(count(helper, 3, 7, Blocks.OAK_LEAVES), 49 - 21, "leaves left");
		helper.succeed();
	}

	@GameTest
	public void sowingPlantsSeeds(GameTestHelper helper) {
		ServerPlayer player = player(helper, TestItems.enchanted(helper, Items.IRON_HOE, 10, "sowing"));
		player.getInventory().setItem(9, new ItemStack(Items.WHEAT_SEEDS, 5));
		fill(helper, 1, 7, Blocks.FARMLAND);
		rightClickTop(helper, player, new BlockPos(3, 1, 3));
		helper.assertValueEqual(count(helper, 2, 7, Blocks.WHEAT), 5, "one for each seed carried");
		player.getInventory().setItem(9, new ItemStack(Items.CARROT, 64));
		rightClickTop(helper, player, new BlockPos(0, 1, 0));
		helper.assertValueEqual(count(helper, 2, 7, Blocks.CARROTS), 10, "10 at rank X");
		helper.succeed();
	}

	@GameTest
	public void verdantCropsStartOneStageGrown(GameTestHelper helper) {
		ServerPlayer player = player(helper, certain(helper, Items.IRON_HOE, "verdant"));
		helper.setBlock(new BlockPos(3, 1, 3), Blocks.FARMLAND);
		helper.setBlock(new BlockPos(3, 2, 3), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
		WorldTweaks.harvest(helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 3)), player);
		helper.assertBlockProperty(new BlockPos(3, 2, 3), CropBlock.AGE, 1);
		helper.succeed();
	}

	@GameTest
	public void bountifulHoesDoubleTheHarvest(GameTestHelper helper) {
		ItemStack hoe = certain(helper, Items.IRON_HOE, "bountiful");
		List<ItemStack> drops = new ArrayList<>(List.of(new ItemStack(Items.WHEAT)));
		ToolEffects.finds(drops, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), ((CropBlock) Blocks.WHEAT).getStateForAge(7), null, hoe);
		helper.assertValueEqual(drops.size(), 2, "ripe wheat");
		ToolEffects.finds(drops, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), Blocks.WHEAT.defaultBlockState(), null, hoe);
		helper.assertValueEqual(drops.size(), 2, "unripe wheat");
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void shepherdingLeadsAnimals(GameTestHelper helper) {
		fill(helper, 0, 8, Blocks.STONE);
		player(helper, TestItems.enchanted(helper, Items.IRON_HOE, 10, "shepherding"));
		var cow = helper.spawn(EntityTypes.COW, new BlockPos(7, 1, 7));
		Vec3 player = helper.absoluteVec(new Vec3(1.5, 1, 1.5));
		helper.succeedWhen(() -> helper.assertTrue(cow.position().distanceTo(player) < 4, "cow walked over: " + cow.position().distanceTo(player)));
	}
}
