package obujekuto.primordial.loot;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/** A random modified item for mob drops and chest loot: a gear type, a material for the level, a rarity and rolls. */
public final class ModifiedGear {
	private static final Set<String> ARMOR = Set.of("helmet", "chestplate", "leggings", "boots");
	private static final Set<String> TOOLS = Set.of("sword", "axe", "spear", "pickaxe", "shovel", "hoe");
	/** Gear with no materials that only shows up from the diamond level on. */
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

	public static ItemStack create(int level, RandomGenerator random) {
		var config = PrimordialConfig.get();
		LootConfig loot = config.loot();
		int maxLevel = config.player().maxLevel();
		List<String> types = ModifierDefinition.ITEM_TYPES.stream()
				.filter(type -> level >= loot.diamondFromLevel() || !LATE.contains(type))
				.filter(type -> config.itemModifiers().values().stream().anyMatch(modifier -> modifier.enabled() && modifier.rollsOn().contains(type)))
				.toList();
		String type = types.get(random.nextInt(types.size()));
		int tier = level >= loot.netheriteFromLevel() ? 3 : level >= loot.diamondFromLevel() ? 2 : level >= loot.ironFromLevel() ? 1 : 0;
		String id;
		if (ARMOR.contains(type) || TOOLS.contains(type)) {
			List<String> materials = (ARMOR.contains(type) ? ARMOR_MATERIALS : TOOL_MATERIALS).get(tier);
			id = materials.get(random.nextInt(materials.size())) + "_" + type;
		} else {
			id = SINGLE.getOrDefault(type, type);
		}
		ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(id)));
		Rarity rarity = config.rarity().itemRarity(level, maxLevel, random.nextDouble());
		ItemModifiers.apply(stack, level, ModifierRolls.roll(config.itemModifiers().values(), type, rarity, level, maxLevel, random));
		return stack;
	}
}
