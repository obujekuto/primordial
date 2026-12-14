package obujekuto.primordial.rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Rolling modifiers from a pool, shared by items and mobs. */
public final class ModifierRolls {
	private ModifierRolls() {
	}

	/**
	 * Rolls modifiers for an item type or mob: as many as the rarity allows (fewer when the type has fewer compatible
	 * modifiers), never the same one twice, picked by weight. Item level decides where in each range values land.
	 */
	public static List<ModifierRoll> roll(Collection<ModifierDefinition> pool, String rollsOn, Rarity rarity, int itemLevel, int maxLevel, RandomGenerator random) {
		List<ModifierDefinition> candidates = new ArrayList<>(pool.stream()
				.filter(modifier -> modifier.enabled() && modifier.weight() > 0 && modifier.rollsOn().contains(rollsOn)).toList());
		int count = Math.min(rarity.rollCount(random), candidates.size());
		List<ModifierRoll> rolls = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			int pick = random.nextInt(candidates.stream().mapToInt(ModifierDefinition::weight).sum());
			int index = 0;
			while (pick >= candidates.get(index).weight()) {
				pick -= candidates.get(index).weight();
				index++;
			}
			ModifierDefinition modifier = candidates.remove(index);
			rolls.add(new ModifierRoll(modifier.id(), rollValue(modifier, itemLevel, maxLevel, random)));
		}
		return rolls;
	}

	/** min + (max − min) × random(0.5 × level share, 0.5 + 0.5 × level share); whole numbers when the range is whole. */
	public static double rollValue(ModifierDefinition modifier, int itemLevel, int maxLevel, RandomGenerator random) {
		double share = Math.clamp((double) itemLevel / maxLevel, 0, 1);
		double fraction = 0.5 * share + random.nextDouble() * 0.5;
		double value = modifier.min() + (modifier.max() - modifier.min()) * fraction;
		boolean whole = modifier.min() == Math.rint(modifier.min()) && modifier.max() == Math.rint(modifier.max());
		return whole ? Math.round(value) : Math.round(value * 100) / 100.0;
	}

	/** A custom modifier's value for its lore line: "12% of damage", "20% chance", "3 seconds". */
	public static String format(double value, String unit) {
		if (unit.startsWith("%") || unit.equals("chance")) {
			String rest = unit.startsWith("%") ? unit.substring(1) : " chance";
			return Math.round(value * 100) + "%" + rest;
		}
		String number = value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
		return number + " " + unit;
	}
}
