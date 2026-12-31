package obujekuto.primordial;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Sealing;
import obujekuto.primordial.loot.ModifiedGear;
import obujekuto.primordial.mob.MobRarity;

/** Curse of Sealing, who hands it out, and the grindstone that removes one enchantment at a time. */
public class SealingGameTest {
	private static ItemStack sealed(GameTestHelper helper, Item item, String... enchantments) {
		ItemStack stack = TestItems.enchanted(helper, item, 3, enchantments);
		Sealing.seal(stack, helper.getLevel().registryAccess());
		return stack;
	}

	private static ServerPlayer survivor(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static ItemStack anvil(GameTestHelper helper, ItemStack left, ItemStack right) {
		AnvilMenu menu = new AnvilMenu(0, survivor(helper).getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(left);
		menu.getSlot(1).set(right);
		menu.createResult();
		return menu.getSlot(2).getItem();
	}

	@GameTest
	public void sealedItemsGainNothingButStillRepair(GameTestHelper helper) {
		ItemStack sword = sealed(helper, Items.DIAMOND_SWORD, "sharpness", "savage");
		sword.setDamageValue(1000);
		helper.assertTrue(anvil(helper, sword, TestItems.enchanted(helper, Items.ENCHANTED_BOOK, 3, "keen")).isEmpty(), Component.literal("no new enchantment"));
		helper.assertTrue(anvil(helper, sword, TestItems.enchanted(helper, Items.ENCHANTED_BOOK, 3, "sharpness")).isEmpty(), Component.literal("no higher rank"));
		helper.assertTrue(anvil(helper, new ItemStack(Items.DIAMOND_SWORD), sword).isEmpty(), Component.literal("its enchantments can't move"));
		helper.assertTrue(anvil(helper, sword, new ItemStack(Items.DIAMOND)).getDamageValue() < 1000, Component.literal("a diamond repairs it"));
		helper.assertTrue(anvil(helper, sword, new ItemStack(Items.DIAMOND_SWORD)).getDamageValue() < 1000, Component.literal("a plain sword repairs it"));
		helper.assertFalse(sealed(helper, Items.DIAMOND_SWORD).isEnchantable(), Component.literal("the enchanting table refuses it, stripped too"));
		helper.succeed();
	}

	@GameTest
	public void grindstoneTakesTheFirstOrLastEnchantment(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(1, 2, 1));
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.GRINDSTONE);
		GrindstoneMenu menu = new GrindstoneMenu(0, survivor(helper).getInventory(), ContainerLevelAccess.create(helper.getLevel(), pos));
		// put on in another order than the tooltip lists them: Sharpness, Keen, Savage
		ItemStack sword = sealed(helper, Items.DIAMOND_SWORD, "savage", "sharpness", "keen");
		List<String> lines = new java.util.ArrayList<>();
		sword.get(DataComponents.ENCHANTMENTS).addToTooltip(Item.TooltipContext.of(helper.getLevel()), line -> lines.add(line.getString()),
				net.minecraft.world.item.TooltipFlag.NORMAL, sword);
		helper.assertValueEqual(lines.stream().map(line -> line.split(" ")[0]).toList(), List.of("Curse", "Sharpness", "Keen", "Savage"), Component.literal("tooltip"));
		menu.getSlot(0).set(sword.copy());
		left(helper, menu, "keen", "savage", "sealing_curse");
		menu.getSlot(1).set(sword.copy());
		helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), Component.literal("two items give nothing"));
		menu.getSlot(0).set(ItemStack.EMPTY);
		left(helper, menu, "sharpness", "keen", "sealing_curse");
		menu.getSlot(1).set(sealed(helper, Items.DIAMOND_SWORD));
		helper.assertTrue(menu.getSlot(2).getItem().isEmpty(), Component.literal("curses stay"));
		menu.getSlot(1).set(TestItems.enchanted(helper, Items.ENCHANTED_BOOK, 3, "keen"));
		helper.assertTrue(menu.getSlot(2).getItem().is(Items.BOOK), Component.literal("an emptied book is a plain book"));
		helper.succeed();
	}

	private static void left(GameTestHelper helper, GrindstoneMenu menu, String... enchantments) {
		helper.assertValueEqual(EnchantmentHelper.getEnchantmentsForCrafting(menu.getSlot(2).getItem()).keySet().stream()
				.map(enchantment -> enchantment.unwrapKey().orElseThrow().identifier().getPath()).collect(java.util.stream.Collectors.toSet()),
				java.util.Set.of(enchantments), Component.literal("what is left"));
	}

	@GameTest
	public void grindstonePaysForWhatItRemoves(GameTestHelper helper) {
		BlockPos at = new BlockPos(1, 2, 1);
		helper.setBlock(at, Blocks.GRINDSTONE);
		ServerPlayer player = survivor(helper);
		GrindstoneMenu menu = new GrindstoneMenu(0, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(at)));
		menu.getSlot(0).set(sealed(helper, Items.DIAMOND_SWORD, "savage", "keen"));
		menu.getSlot(2).onTake(player, menu.getSlot(2).getItem());
		helper.assertTrue(helper.getEntities(EntityTypes.EXPERIENCE_ORB).isEmpty(), Component.literal("nothing for a sealed item"));
		var disenchant = helper.getLevel().getServer().getAdvancements().get(Primordial.id("treasure/disenchant"));
		helper.assertTrue(player.getAdvancements().getOrStartProgress(disenchant).isDone(), Component.literal("Off the List"));
		menu.getSlot(0).set(TestItems.enchanted(helper, Items.DIAMOND_SWORD, 3, "savage", "keen"));
		menu.getSlot(2).onTake(player, menu.getSlot(2).getItem());
		// Keen III is worth 21, and vanilla pays half to all of it
		int paid = helper.getEntities(EntityTypes.EXPERIENCE_ORB).stream().mapToInt(orb -> orb.getValue()).sum();
		helper.assertTrue(paid > 0 && paid <= 21, Component.literal("XP for one enchantment: " + paid));
		helper.succeed();
	}

	@GameTest
	public void smithsSellPlainEnchantedAndSealedGear(GameTestHelper helper) {
		var professions = helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION);
		for (ResourceKey<VillagerProfession> smith : List.of(VillagerProfession.ARMORER, VillagerProfession.TOOLSMITH, VillagerProfession.WEAPONSMITH)) {
			int[] kinds = new int[3];
			for (int i = 0; i < 40; i++) {
				var villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(1, 2, 1));
				for (int level = 1; level <= 5; level++) {
					villager.setVillagerData(villager.getVillagerData().withProfession(professions.getOrThrow(smith)).withLevel(level));
					villager.setOffers(null);
					for (MerchantOffer offer : villager.getOffers()) {
						ItemStack gear = offer.getResult();
						if (ItemModifiers.type(gear) == null || gear.is(Items.SHIELD)) {
							continue;
						}
						int ranks = ItemModifiers.rankSum(gear);
						boolean sealed = Sealing.isSealed(gear);
						kinds[sealed ? 2 : ranks > 0 ? 1 : 0]++;
						boolean diamond = gear.getItem().toString().contains("diamond");
						helper.assertTrue(sealed ? ranks >= (diamond ? 20 : 12) && ranks <= (diamond ? 24 : 16) && offer.getMaxUses() == 1 : ranks <= 9,
								Component.literal(gear + " " + gear.getEnchantments()));
						helper.assertTrue(offer.getItemCostA().count() <= 64 && offer.getItemCostB().isPresent() == diamond, Component.literal("price of " + gear));
					}
				}
				villager.discard();
			}
			helper.assertTrue(kinds[0] > 0 && kinds[1] > 0 && kinds[2] > 0, Component.literal(smith.identifier() + " " + java.util.Arrays.toString(kinds)));
		}
		helper.succeed();
	}

	@GameTest
	public void mostSpawnedGearDropsSealed(GameTestHelper helper) {
		ServerPlayer player = survivor(helper);
		var level = helper.getLevel();
		for (int i = 0; i < 100; i++) {
			var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
			MobRarity.assign(zombie, MobData.COMMON);
			zombie.setItemSlot(EquipmentSlot.HEAD, TestItems.enchanted(helper, Items.IRON_HELMET, 1, "reinforced"));
			zombie.setDropChance(EquipmentSlot.HEAD, 1);
			zombie.hurtServer(level, player.damageSources().playerAttack(player), 100000);
		}
		// picked-up gear always drops and is never sealed
		var zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, MobData.COMMON);
		zombie.setItemSlot(EquipmentSlot.HEAD, TestItems.enchanted(helper, Items.DIAMOND_HELMET, 1, "reinforced"));
		zombie.setGuaranteedDrop(EquipmentSlot.HEAD);
		zombie.hurtServer(level, player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			// one may fly out of the test's bounds
			var helmets = helper.getEntities(EntityTypes.ITEM).stream().map(item -> item.getItem()).filter(item -> item.is(Items.IRON_HELMET)).toList();
			long sealed = helmets.stream().filter(Sealing::isSealed).count();
			helper.assertTrue(helmets.size() > 90 && sealed > 60 && sealed < helmets.size(), Component.literal(sealed + " of " + helmets.size() + " sealed"));
			var drop = helper.getEntities(EntityTypes.ITEM).stream().map(item -> item.getItem()).filter(item -> item.is(Items.DIAMOND_HELMET)).findFirst();
			helper.assertTrue(drop.isPresent() && !Sealing.isSealed(drop.get()), Component.literal("picked-up helmet " + drop));
			helper.succeed();
		});
	}

	@GameTest
	public void chestsHoldStrongerSealedGear(GameTestHelper helper) {
		var config = PrimordialConfig.get().enchanting();
		for (int i = 0; i < 200; i++) {
			boolean diamond = i % 2 == 0;
			ItemStack gear = ModifiedGear.sealed(diamond, helper.getLevel().registryAccess(), ThreadLocalRandom.current());
			int ranks = ItemModifiers.rankSum(gear);
			helper.assertTrue(Sealing.isSealed(gear) && ranks <= (diamond ? config.sealedChestDiamondMaxRanks() : config.sealedChestMaxRanks())
					&& ranks >= (diamond ? config.sealedChestDiamondMinRanks() : config.sealedChestMinRanks())
					&& ItemModifiers.enchantmentCount(gear) <= config.maxEnchantments(), Component.literal(gear + " " + gear.getEnchantments()));
		}
		helper.succeed();
	}
}
