package obujekuto.primordial.loot;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Sealing;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.Rarity;

/** Random enchanted gear and books for mob drops and chest loot: rarer loot comes in better materials. */
public final class ModifiedGear {
	private static final Set<String> ARMOR = Set.of("helmet", "chestplate", "leggings", "boots");
	private static final Set<String> TOOLS = Set.of("sword", "axe", "spear", "pickaxe", "shovel", "hoe");
	/** Gear with no materials that only comes as Epic or Legendary loot. */
	private static final Set<String> LATE = Set.of("elytra", "mace", "trident");
	/** Gear chests hold sealed. */
	private static final List<String> SEALED = List.of("sword", "axe", "spear", "bow", "crossbow", "pickaxe", "shovel", "hoe",
			"helmet", "chestplate", "leggings", "boots");
	/** Item ids of types with one item, where it differs from the type name. */
	private static final Map<String, String> SINGLE = Map.of("fishing_rod", "fishing_rod");

	/** Materials by tier: below iron, iron, diamond, netherite. */
	private static final List<List<String>> ARMOR_MATERIALS = List.of(List.of("leather", "chainmail", "copper"), List.of("iron", "golden"),
			List.of("diamond"), List.of("netherite"));
	private static final List<List<String>> TOOL_MATERIALS = List.of(List.of("wooden", "stone", "copper"), List.of("iron", "golden"),
			List.of("diamond"), List.of("netherite"));

	private ModifiedGear() {
	}

	/** A random piece of gear of this rarity: Uncommon below iron, Rare iron, Epic diamond, Legendary netherite. */
	public static ItemStack gear(Rarity rarity, HolderLookup.Provider registries, RandomGenerator random) {
		boolean late = rarity.compareTo(Rarity.EPIC) >= 0;
		List<String> types = ModifierDefinition.ITEM_TYPES.stream().filter(type -> late || !LATE.contains(type)).toList();
		String type = types.get(random.nextInt(types.size()));
		int tier = Math.max(0, rarity.ordinal() - 1);
		String id;
		if (ARMOR.contains(type) || TOOLS.contains(type)) {
			List<String> materials = (ARMOR.contains(type) ? ARMOR_MATERIALS : TOOL_MATERIALS).get(tier);
			id = materials.get(random.nextInt(materials.size())) + "_" + type;
		} else {
			id = SINGLE.getOrDefault(type, type);
		}
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
		ItemModifiers.enchant(stack, rarity, registries, random);
		return stack;
	}

	/** A sealed piece of iron or diamond gear for a chest. Bows and crossbows only differ in ranks. */
	public static ItemStack sealed(boolean diamond, HolderLookup.Provider registries, RandomGenerator random) {
		String type = SEALED.get(random.nextInt(SEALED.size()));
		String id = type.endsWith("bow") ? type : (diamond ? "diamond_" : "iron_") + type;
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
		var config = PrimordialConfig.get().enchanting();
		int ranks = diamond ? random.nextInt(config.sealedChestDiamondMinRanks(), config.sealedChestDiamondMaxRanks() + 1)
				: random.nextInt(config.sealedChestMinRanks(), config.sealedChestMaxRanks() + 1);
		ItemModifiers.enchant(stack, ranks, config.sealedTopRank(), registries, random);
		Sealing.seal(stack, registries);
		return stack;
	}

	/** An enchanted book of this rarity. */
	public static ItemStack book(Rarity rarity, HolderLookup.Provider registries, RandomGenerator random) {
		ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
		ItemModifiers.enchant(stack, rarity, registries, random);
		return stack;
	}

	/**
	 * A Legendary mob's book: rolled like any book of this rarity, then one of its enchantments that ranks to X is raised
	 * to X, or one is added when none does.
	 */
	public static ItemStack legendaryBook(Rarity rarity, HolderLookup.Provider registries, RandomGenerator random) {
		ItemStack stack = book(rarity, registries, random);
		int maxRank = PrimordialConfig.get().enchanting().maxRank();
		List<Holder<Enchantment>> ranked = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).keySet().stream()
				.filter(enchantment -> enchantment.value().getMaxLevel() >= maxRank).toList();
		if (ranked.isEmpty()) {
			for (int tries = 0; tries < 20 && ranked.isEmpty(); tries++) {
				ItemModifiers.addRandom(stack, registries, top -> top, random);
				ranked = stack.get(DataComponents.STORED_ENCHANTMENTS).keySet().stream()
						.filter(enchantment -> enchantment.value().getMaxLevel() >= maxRank).toList();
			}
		}
		if (!ranked.isEmpty()) {
			Holder<Enchantment> raised = ranked.get(random.nextInt(ranked.size()));
			EnchantmentHelper.updateEnchantments(stack, enchantments -> enchantments.set(raised, maxRank));
		}
		ItemModifiers.draw(stack);
		return stack;
	}
}
