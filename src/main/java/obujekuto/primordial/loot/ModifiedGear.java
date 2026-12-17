package obujekuto.primordial.loot;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.Rarity;

/** Random enchanted gear and books for mob drops and chest loot: rarer loot comes in better materials. */
public final class ModifiedGear {
	private static final Set<String> ARMOR = Set.of("helmet", "chestplate", "leggings", "boots");
	private static final Set<String> TOOLS = Set.of("sword", "axe", "spear", "pickaxe", "shovel", "hoe");
	/** Gear with no materials that only comes as Epic or Legendary loot. */
	private static final Set<String> LATE = Set.of("elytra", "mace", "trident");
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

	/** An enchanted book of this rarity. */
	public static ItemStack book(Rarity rarity, HolderLookup.Provider registries, RandomGenerator random) {
		ItemStack stack = new ItemStack(Items.ENCHANTED_BOOK);
		ItemModifiers.enchant(stack, rarity, registries, random);
		return stack;
	}
}
