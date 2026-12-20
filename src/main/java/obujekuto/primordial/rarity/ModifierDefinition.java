package obujekuto.primordial.rarity;

import java.util.List;

/**
 * One configurable item or mob modifier: its display name, what it does, value range and unit, roll weight, and the item
 * types or mobs it can roll on. Loaded from item_modifiers.json; values are already validated.
 */
public record ModifierDefinition(String id, String name, String description, double min, double max, String unit, int weight, boolean enabled, List<String> rollsOn, double fromDanger) {
	/** Item types of the Item modifiers sheet, in column order. Each has an item tag primordial:modifier_types/<type>. */
	public static final List<String> ITEM_TYPES = List.of("helmet", "chestplate", "leggings", "boots", "elytra", "shield",
			"sword", "axe", "spear", "mace", "trident", "bow", "crossbow", "pickaxe", "shovel", "hoe", "fishing_rod", "wolf_armor");

	/** How many ranks the modifier has: one when its value can't change, otherwise {@code maxRank}. */
	public int ranks(int maxRank) {
		return min == max ? 1 : maxRank;
	}

	/**
	 * The value at a rank: min at rank 1 moving evenly to max at the top rank, whole numbers when the range is whole.
	 * Min may be above max, for modifiers that get stronger as the number goes down (a shorter cooldown).
	 */
	public double value(int rank, int maxRank) {
		int ranks = ranks(maxRank);
		double value = ranks == 1 ? max : min + (max - min) * (rank - 1) / (ranks - 1);
		boolean whole = min == Math.rint(min) && max == Math.rint(max);
		return whole ? Math.round(value) : value;
	}
}
