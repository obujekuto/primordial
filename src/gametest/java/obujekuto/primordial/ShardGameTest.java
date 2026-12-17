package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import net.minecraft.world.level.block.Block;
import obujekuto.primordial.loot.DiamondNuggets;
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.loot.ShardCrafting;
import obujekuto.primordial.loot.ShardItems;
import net.minecraft.core.component.DataComponents;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.rarity.Rarity;

public class ShardGameTest {
	private static SmithingMenu smithing(GameTestHelper helper, ServerPlayer player) {
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.SMITHING_TABLE);
		return new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
	}

	/** A looted sword: only looted gear takes shards and scraps. */
	private static ItemStack sword(GameTestHelper helper, String... modifiers) {
		ItemStack sword = crafted(helper, modifiers);
		ItemData.set(sword, ItemData.get(sword).orElseThrow().withLooted());
		return sword;
	}

	private static ItemStack crafted(GameTestHelper helper, String... modifiers) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 2, modifiers);
		ItemModifiers.draw(sword);
		return sword;
	}

	@GameTest
	public void craftedGearTakesNoShardsAndGrindsLikeVanilla(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		SmithingMenu smithing = smithing(helper, player);
		smithing.getSlot(1).set(crafted(helper, "keen"));
		smithing.getSlot(2).set(ShardItems.shard(Shard.TIDES, 1));
		helper.assertTrue(smithing.getSlot(3).getItem().isEmpty(), Component.literal("no shard on crafted gear"));

		helper.setBlock(new BlockPos(2, 1, 1), Blocks.GRINDSTONE);
		GrindstoneMenu grindstone = new GrindstoneMenu(2, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1))));
		grindstone.getSlot(0).set(crafted(helper, "keen", "savage"));
		ItemStack result = grindstone.getSlot(2).getItem();
		helper.assertTrue(result.is(Items.IRON_SWORD) && ShardItems.ofFragment(result).isEmpty(), Component.literal("vanilla disenchant, got " + result));
		helper.succeed();
	}

	@GameTest
	public void scrappingGivesNoExperience(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.GRINDSTONE);
		GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
		menu.getSlot(0).set(sword(helper, "keen", "savage", "vampiric", "venomous"));
		menu.getSlot(2).onTake(player, menu.getSlot(2).getItem());
		helper.assertTrue(helper.getEntities(net.minecraft.world.entity.EntityTypes.EXPERIENCE_ORB).isEmpty(), Component.literal("no XP orbs"));
		helper.succeed();
	}

	@GameTest
	public void tidesAddsAnEnchantmentAndRaisesRarity(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		menu.getSlot(1).set(sword(helper, "keen", "vampiric", "venomous"));

		menu.getSlot(2).set(ShardItems.shard(Shard.TIDES, 1));
		ItemStack result = menu.getSlot(3).getItem();
		helper.assertValueEqual(result.getEnchantments().size(), 3, Component.literal("preview hides the roll"));
		helper.assertTrue(result.get(DataComponents.LORE).lines().stream().anyMatch(l -> l.getString().equals("+New enchantment")),
				Component.literal("preview lore"));
		ServerPlayer holder = helper.makeMockServerPlayerInLevel();
		result = result.copy();
		result.inventoryTick(helper.getLevel(), holder, null);
		ItemData data = ItemData.get(result).orElseThrow();
		helper.assertValueEqual(result.getEnchantments().size(), 4, Component.literal("enchantments"));
		helper.assertTrue(data.pendingShard().isEmpty(), Component.literal("resolved"));
		helper.assertValueEqual(data.rarity(), Rarity.RARE, Component.literal("Uncommon with 4 becomes Rare"));
		helper.assertValueEqual(ItemEffects.value(result, "keen"), ItemEffects.value(sword(helper, "keen"), "keen"), Component.literal("keeps its ranks"));
		helper.assertFalse(result.get(DataComponents.LORE).lines().stream().anyMatch(l -> l.getString().equals("+New enchantment")),
				Component.literal("preview lore gone"));
		helper.succeed();
	}

	@GameTest
	public void shardsOnlyFitTheirRarity(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		menu.getSlot(1).set(sword(helper, "keen"));
		menu.getSlot(2).set(ShardItems.shard(Shard.RESONANCE, 1));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("Resonance on Uncommon"));
		menu.getSlot(2).set(new ItemStack(Items.PRISMARINE_SHARD));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("vanilla prismarine shard"));
		helper.succeed();
	}

	@GameTest
	public void echoesRerollsOne(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		List<String> modifiers = List.of("keen", "savage", "vampiric", "venomous", "withering", "crippling", "weakening");
		menu.getSlot(1).set(sword(helper, modifiers.toArray(String[]::new)));
		menu.getSlot(2).set(ShardItems.shard(Shard.ECHOES, 1));
		ItemStack result = menu.getSlot(3).getItem().copy();
		ShardCrafting.resolve(result, helper.getLevel().registryAccess());
		helper.assertValueEqual(result.getEnchantments().size(), 7, Component.literal("still seven"));
		long kept = result.getEnchantments().keySet().stream().filter(e -> modifiers.stream().anyMatch(id -> e.is(Primordial.id(id)))).count();
		helper.assertTrue(kept >= 6, Component.literal("at most one replaced, kept " + kept));
		helper.succeed();
	}

	@GameTest
	public void fragmentsCraftIntoAShard(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.CRAFTING_TABLE);
		CraftingMenu menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
		for (int slot = 1; slot <= 9; slot++) {
			menu.getSlot(slot).set(ShardItems.fragment(Shard.RESONANCE, 1));
		}
		helper.assertValueEqual(ShardItems.ofShard(menu.getSlot(0).getItem()).orElse(null), Shard.RESONANCE, Component.literal("result"));
		menu.getSlot(9).set(ItemStack.EMPTY);
		helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), Component.literal("eight fragments make nothing"));
		for (int slot = 1; slot <= 9; slot++) {
			menu.getSlot(slot).set(ShardItems.fragment(Shard.TIDES, 1));
		}
		helper.assertTrue(ShardItems.ofShard(menu.getSlot(0).getItem()).isPresent(), Component.literal("tides fragments override prismarine bricks"));
		menu.getSlot(0).onTake(player, menu.getSlot(0).getItem());
		helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), Component.literal("fragments used up"));
		helper.succeed();
	}

	@GameTest
	public void grindstoneScrapsEnchantedGearIntoFragments(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.GRINDSTONE);
		GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
		menu.getSlot(0).set(sword(helper, "keen", "savage", "vampiric", "venomous"));
		ItemStack result = menu.getSlot(2).getItem();
		helper.assertValueEqual(ShardItems.ofFragment(result).orElse(null), Shard.RESONANCE, Component.literal("Rare scraps into Resonance fragments"));
		helper.assertTrue(result.getCount() >= 1 && result.getCount() <= 2, Component.literal("count " + result.getCount()));

		menu.getSlot(1).set(new ItemStack(Items.IRON_SWORD));
		helper.assertFalse(ShardItems.ofFragment(menu.getSlot(2).getItem()).isPresent(), Component.literal("two items repair instead"));
		menu.getSlot(1).set(ItemStack.EMPTY);
		menu.getSlot(2).onTake(player, menu.getSlot(2).getItem());
		helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), Component.literal("item destroyed"));
		helper.succeed();
	}

	@GameTest
	public void diamondsDropAsNuggetsAndNineMakeOne(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, Blocks.DIAMOND_ORE);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		List<ItemStack> drops = Block.getDrops(Blocks.DIAMOND_ORE.defaultBlockState(), helper.getLevel(), helper.absolutePos(pos), null, player,
				new ItemStack(Items.IRON_PICKAXE));
		helper.assertTrue(drops.size() == 1 && DiamondNuggets.is(drops.getFirst()), Component.literal("diamond ore drops " + drops));

		helper.setBlock(new BlockPos(2, 1, 1), Blocks.CRAFTING_TABLE);
		CraftingMenu menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1))));
		for (int slot = 1; slot <= 9; slot++) {
			menu.getSlot(slot).set(DiamondNuggets.nugget(1));
		}
		helper.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND), Component.literal("nine nuggets make a diamond"));
		for (int slot = 1; slot <= 9; slot++) {
			menu.getSlot(slot).set(ItemStack.EMPTY);
		}
		menu.getSlot(1).set(DiamondNuggets.nugget(1));
		menu.getSlot(2).set(new ItemStack(Items.PAPER));
		menu.getSlot(3).set(new ItemStack(Items.GUNPOWDER));
		helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), Component.literal("no firework rocket from a nugget"));
		helper.succeed();
	}
}
