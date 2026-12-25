package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.item.VanillaRanks;

public class VanillaCopyGameTest {
	private static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
		return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static ItemStack enchanted(GameTestHelper helper, net.minecraft.world.item.Item item, ResourceKey<Enchantment> key, int level) {
		ItemStack stack = new ItemStack(item);
		stack.enchant(enchantment(helper, key), level);
		return stack;
	}

	@GameTest
	public void vanillaEnchantmentsStayVanilla(GameTestHelper helper) {
		helper.assertValueEqual(enchantment(helper, Enchantments.SHARPNESS).value().getMaxLevel(), 5, Component.literal("vanilla Sharpness top level"));
		helper.assertValueEqual(enchantment(helper, Enchantments.MULTISHOT).value().getMaxLevel(), 1, Component.literal("vanilla Multishot top level"));
		helper.assertValueEqual(enchantment(helper, Enchantments.PROTECTION).value().description().getString(), "Protection",
				Component.literal("vanilla Protection keeps its name"));
		helper.assertValueEqual(enchantment(helper, VanillaRanks.MELEE_PROTECTION).value().description().getString(), "Melee Protection",
				Component.literal("the copy's name"));
		var pig = helper.spawn(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(1, 2, 1));
		helper.assertValueEqual(EnchantmentHelper.modifyDamage(helper.getLevel(), enchanted(helper, Items.IRON_SWORD, Enchantments.SHARPNESS, 5), pig,
				helper.getLevel().damageSources().generic(), 0), 3f, Component.literal("vanilla Sharpness V is +3"));
		helper.assertTrue(enchantment(helper, VanillaRanks.SHARPNESS).is(EnchantmentTags.IN_ENCHANTING_TABLE), Component.literal("copy in enchanting tables"));
		helper.assertFalse(enchantment(helper, Enchantments.SHARPNESS).is(EnchantmentTags.IN_ENCHANTING_TABLE), Component.literal("vanilla not in enchanting tables"));
		helper.assertFalse(enchantment(helper, Enchantments.MENDING).is(EnchantmentTags.ON_RANDOM_LOOT), Component.literal("vanilla Mending not in loot"));
		helper.assertTrue(enchantment(helper, VanillaRanks.MENDING).is(EnchantmentTags.TRADEABLE), Component.literal("copy of Mending traded"));
		for (var tag : java.util.List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.ON_RANDOM_LOOT, EnchantmentTags.TRADEABLE,
				EnchantmentTags.ON_MOB_SPAWN_EQUIPMENT, EnchantmentTags.ON_TRADED_EQUIPMENT)) {
			helper.assertFalse(enchantment(helper, Enchantments.PROTECTION).is(tag), Component.literal("vanilla Protection not in " + tag.location()));
			helper.assertTrue(enchantment(helper, VanillaRanks.MELEE_PROTECTION).is(tag), Component.literal("Melee Protection in " + tag.location()));
		}
		helper.assertFalse(enchantment(helper, Enchantments.FIRE_PROTECTION).is(EnchantmentTags.TRADEABLE), Component.literal("vanilla Fire Protection not traded"));
		helper.succeed();
	}

	@GameTest
	public void copiesKeepVanillaExclusivity(GameTestHelper helper) {
		String[][] exclusive = {{"sharpness", "smite"}, {"sharpness", "breach"}, {"multishot", "piercing"},
				{"melee_protection", "fire_protection"}, {"blast_protection", "projectile_protection"}, {"fortune", "silk_touch"},
				{"depth_strider", "frost_walker"}, {"riptide", "loyalty"}, {"insulated", "permeable"}, {"sweeping_edge", "swift_strike"}};
		for (String[] pair : exclusive) {
			helper.assertFalse(Enchantment.areCompatible(enchantment(helper, key(pair[0])), enchantment(helper, key(pair[1]))),
					Component.literal(pair[0] + " with " + pair[1]));
		}
		String[] protections = {"melee_protection", "projectile_protection", "blast_protection", "fire_protection", "frost_protection", "poison_protection",
				"wither_protection", "resilient"};
		for (String one : protections) {
			for (String other : protections) {
				helper.assertFalse(Enchantment.areCompatible(enchantment(helper, key(one)), enchantment(helper, key(other))), Component.literal(one + " with " + other));
			}
			helper.assertTrue(Enchantment.areCompatible(enchantment(helper, key(one)), enchantment(helper, key("insulated"))), Component.literal(one + " with Insulated"));
		}
		String[] elements = {"fire_aspect", "flame", "frostbitten", "venomous", "withering"};
		for (String one : elements) {
			for (String other : elements) {
				helper.assertFalse(Enchantment.areCompatible(enchantment(helper, key(one)), enchantment(helper, key(other))), Component.literal(one + " with " + other));
			}
			helper.assertTrue(Enchantment.areCompatible(enchantment(helper, key(one)), enchantment(helper, key("sharpness"))), Component.literal(one + " with Sharpness"));
		}
		helper.assertFalse(Enchantment.areCompatible(enchantment(helper, VanillaRanks.SHARPNESS), enchantment(helper, Enchantments.SMITE)),
				Component.literal("copy with vanilla's set"));
		helper.assertFalse(Enchantment.areCompatible(enchantment(helper, VanillaRanks.UNBREAKING), enchantment(helper, Enchantments.UNBREAKING)),
				Component.literal("copy with its original"));
		helper.assertTrue(Enchantment.areCompatible(enchantment(helper, VanillaRanks.INFINITY), enchantment(helper, VanillaRanks.MENDING)),
				Component.literal("Infinity with Mending"));
		helper.assertTrue(Enchantment.areCompatible(enchantment(helper, VanillaRanks.SHARPNESS), enchantment(helper, VanillaRanks.UNBREAKING)),
				Component.literal("Sharpness with Unbreaking"));
		helper.succeed();
	}

	private static ResourceKey<Enchantment> key(String id) {
		return ResourceKey.create(Registries.ENCHANTMENT, Primordial.id(id));
	}

	@GameTest
	public void vanillaEnchantmentsBecomeCopies(GameTestHelper helper) {
		ItemStack sword = enchanted(helper, Items.IRON_SWORD, Enchantments.SHARPNESS, 5);
		sword.enchant(enchantment(helper, Enchantments.MENDING), 1);
		sword.enchant(enchantment(helper, Enchantments.VANISHING_CURSE), 1);
		helper.assertTrue(VanillaRanks.convert(sword, helper.getLevel().registryAccess()), Component.literal("converted"));
		ItemEnchantments enchantments = sword.getEnchantments();
		// vanilla Sharpness V is +3 damage; the copy gives +0.4 per rank
		helper.assertValueEqual(enchantments.getLevel(enchantment(helper, VanillaRanks.SHARPNESS)), 7, Component.literal("Sharpness V becomes VII"));
		helper.assertValueEqual(enchantments.getLevel(enchantment(helper, VanillaRanks.MENDING)), 7, Component.literal("Mending, 2 durability per XP, becomes VII"));
		helper.assertValueEqual(enchantments.getLevel(enchantment(helper, Enchantments.SHARPNESS)), 0, Component.literal("vanilla Sharpness gone"));
		helper.assertValueEqual(enchantments.getLevel(enchantment(helper, Enchantments.VANISHING_CURSE)), 1, Component.literal("curses stay"));

		ItemStack book = EnchantmentHelper.createBook(new EnchantmentInstance(enchantment(helper, Enchantments.FIRE_PROTECTION), 4));
		VanillaRanks.convert(book, helper.getLevel().registryAccess());
		helper.assertValueEqual(book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(enchantment(helper, VanillaRanks.FIRE_PROTECTION)), 8,
				Component.literal("Fire Protection IV (32%) becomes Primordial's VIII"));
		ItemStack helmet = enchanted(helper, Items.IRON_HELMET, Enchantments.PROTECTION, 4);
		VanillaRanks.convert(helmet, helper.getLevel().registryAccess());
		helper.assertValueEqual(helmet.getEnchantments().getLevel(enchantment(helper, VanillaRanks.MELEE_PROTECTION)), 4, Component.literal("Protection IV (16%) becomes Melee Protection IV"));
		ItemStack pickaxe = enchanted(helper, Items.IRON_PICKAXE, Enchantments.SILK_TOUCH, 1);
		VanillaRanks.convert(pickaxe, helper.getLevel().registryAccess());
		helper.assertValueEqual(pickaxe.getEnchantments().getLevel(enchantment(helper, VanillaRanks.SILK_TOUCH)), 10, Component.literal("Silk Touch, which always works, becomes X"));
		ItemStack boots = enchanted(helper, Items.IRON_BOOTS, Enchantments.FEATHER_FALLING, 2);
		VanillaRanks.convert(boots, helper.getLevel().registryAccess());
		helper.assertValueEqual(boots.getEnchantments().getLevel(enchantment(helper, VanillaRanks.FEATHER_FALLING)), 4, Component.literal("Feather Falling II (24%) becomes IV"));
		helper.succeed();
	}

	@GameTest
	public void gearHasTheConfiguredEnchantability(GameTestHelper helper) {
		obujekuto.primordial.core.config.PrimordialConfig.get().enchantability().forEach((id, value) -> {
			var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse(id));
			helper.assertTrue(item.isPresent(), Component.literal(id + " exists"));
			helper.assertValueEqual(new ItemStack(item.get()).get(DataComponents.ENCHANTABLE).value(), value.intValue(), Component.literal(id));
		});
		helper.assertValueEqual(new ItemStack(Items.GOLDEN_CHESTPLATE).get(DataComponents.ENCHANTABLE).value(), 40, Component.literal("gold"));
		helper.succeed();
	}

	@GameTest
	public void multishotXGoesOnACrossbow(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		AnvilMenu menu = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
		menu.getSlot(0).set(new ItemStack(Items.CROSSBOW));
		menu.getSlot(1).set(EnchantmentHelper.createBook(new EnchantmentInstance(enchantment(helper, VanillaRanks.MULTISHOT), 10)));
		menu.createResult();
		helper.assertValueEqual(menu.getSlot(2).getItem().getEnchantments().getLevel(enchantment(helper, VanillaRanks.MULTISHOT)), 10,
				Component.literal("Multishot X from the anvil"));
		helper.assertTrue(new ItemStack(Items.CROSSBOW).canBeEnchantedWith(enchantment(helper, VanillaRanks.MULTISHOT), EnchantingContext.PRIMARY),
				Component.literal("Multishot in the enchanting table"));
		helper.succeed();
	}

	@GameTest
	public void vanillaLootSeesTheCopies(GameTestHelper helper) {
		ItemStack pickaxe = enchanted(helper, Items.DIAMOND_PICKAXE, VanillaRanks.FORTUNE, 7);
		helper.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(enchantment(helper, Enchantments.FORTUNE), pickaxe), 7,
				Component.literal("loot asking for Fortune gets the copy's rank"));
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.GLASS);
		var drops = Block.getDrops(Blocks.GLASS.defaultBlockState(), helper.getLevel(), helper.absolutePos(pos), null, null,
				enchanted(helper, Items.DIAMOND_PICKAXE, VanillaRanks.SILK_TOUCH, 10));
		helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.GLASS), Component.literal("Silk Touch X keeps glass: " + drops));
		helper.succeed();
	}
}
