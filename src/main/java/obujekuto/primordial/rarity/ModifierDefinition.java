package obujekuto.primordial.rarity;

import java.util.List;

/**
 * One configurable item or mob modifier: its display name, value range and unit, roll weight, and the item
 * types or mobs it can roll on. Loaded from item_modifiers.json; values are already validated.
 */
public record ModifierDefinition(String id, String name, double min, double max, String unit, int weight, boolean enabled, List<String> rollsOn) {
	/** Item types of the Item modifiers sheet, in column order. Each has an item tag primordial:modifier_types/<type>. */
	public static final List<String> ITEM_TYPES = List.of("helmet", "chestplate", "leggings", "boots", "elytra", "shield",
			"sword", "axe", "spear", "mace", "trident", "bow", "crossbow", "pickaxe", "shovel", "hoe", "fishing_rod");
}
