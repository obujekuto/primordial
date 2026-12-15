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
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.loot.ShardCrafting;
import obujekuto.primordial.loot.ShardItems;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

public class ShardGameTest {
	private static SmithingMenu smithing(GameTestHelper helper, ServerPlayer player) {
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.SMITHING_TABLE);
		return new SmithingMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
	}

	private static ItemStack sword(ModifierRoll... rolls) {
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		ItemModifiers.apply(sword, 40, List.of(rolls));
		return sword;
	}

	@GameTest
	public void tidesAddsAModifierAndRaisesRarity(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		menu.getSlot(1).set(sword(new ModifierRoll("long_reach", 2), new ModifierRoll("vampiric", 0.1)));

		menu.getSlot(2).set(ShardItems.shard(Shard.TIDES, 1));
		ItemStack result = menu.getSlot(3).getItem();
		helper.assertValueEqual(ItemData.get(result).orElseThrow().modifiers().size(), 2, Component.literal("preview hides the roll"));
		helper.assertTrue(result.get(net.minecraft.core.component.DataComponents.LORE).lines().stream().anyMatch(l -> l.getString().equals("+New modifier")),
				Component.literal("preview lore"));
		helper.assertValueEqual(result.get(net.minecraft.core.component.DataComponents.RARITY), net.minecraft.world.item.Rarity.RARE,
				Component.literal("preview shows the new rarity"));
		ServerPlayer holder = helper.makeMockServerPlayerInLevel();
		result = result.copy();
		result.inventoryTick(helper.getLevel(), holder, null);
		ItemData data = ItemData.get(result).orElseThrow();
		helper.assertValueEqual(data.modifiers().size(), 3, Component.literal("modifiers"));
		helper.assertTrue(data.pendingShard().isEmpty(), Component.literal("resolved"));
		helper.assertValueEqual(data.rarity(), Rarity.RARE, Component.literal("Uncommon with 3 becomes Rare"));
		helper.assertValueEqual(data.modifiers().subList(0, 2), List.of(new ModifierRoll("long_reach", 2), new ModifierRoll("vampiric", 0.1)),
				Component.literal("keeps its rolls"));

		helper.succeed();
	}

	@GameTest
	public void shardsOnlyFitTheirRarity(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		menu.getSlot(1).set(sword(new ModifierRoll("long_reach", 2)));
		menu.getSlot(2).set(ShardItems.shard(Shard.RESONANCE, 1));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("Resonance on Uncommon"));
		menu.getSlot(2).set(new ItemStack(Items.PRISMARINE_SHARD));
		helper.assertTrue(menu.getSlot(3).getItem().isEmpty(), Component.literal("vanilla prismarine shard"));
		helper.succeed();
	}

	@GameTest
	public void echoesRerollsOne(GameTestHelper helper) {
		SmithingMenu menu = smithing(helper, helper.makeMockServerPlayerInLevel());
		List<ModifierRoll> rolls = List.of(new ModifierRoll("long_reach", 2), new ModifierRoll("vampiric", 0.1), new ModifierRoll("venomous", 3),
				new ModifierRoll("withering", 0.2), new ModifierRoll("crippling", 0.1));
		menu.getSlot(1).set(sword(rolls.toArray(ModifierRoll[]::new)));
		menu.getSlot(2).set(ShardItems.shard(Shard.ECHOES, 1));
		ItemStack result = menu.getSlot(3).getItem().copy();
		ShardCrafting.resolve(result);
		List<ModifierRoll> after = ItemData.get(result).orElseThrow().modifiers();
		helper.assertValueEqual(after.size(), 5, Component.literal("still five"));
		helper.assertValueEqual(after.stream().filter(rolls::contains).count(), 4L, Component.literal("four kept"));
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
	public void grindstoneScrapsModifiedGearIntoFragments(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.GRINDSTONE);
		GrindstoneMenu menu = new GrindstoneMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
		menu.getSlot(0).set(sword(new ModifierRoll("long_reach", 2), new ModifierRoll("vampiric", 0.1), new ModifierRoll("venomous", 3)));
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
}
