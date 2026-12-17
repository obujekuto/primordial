package obujekuto.primordial.rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Rolling modifiers from a pool, shared by items and mobs. */
public final class ModifierRolls {
	private ModifierRolls() {
	}

	/**
	 * Rolls modifiers for an item type or mob: as many as the rarity allows (fewer when the type has fewer compatible
	 * modifiers), never the same one twice, picked by weight. {@code danger} (0 to 1) decides which modifiers can
	 * roll and where in each range values land.
	 */
	public static List<ModifierRoll> roll(Collection<ModifierDefinition> pool, String rollsOn, Rarity rarity, double danger, RandomGenerator random) {
		return roll(pool, rollsOn, rarity.rollCount(random), danger, random);
	}

	/** {@code count} modifiers, or fewer when the type has fewer compatible ones. */
	public static List<ModifierRoll> roll(Collection<ModifierDefinition> pool, String rollsOn, int count, double danger, RandomGenerator random) {
		List<ModifierRoll> rolls = new ArrayList<>();
		Set<String> taken = new HashSet<>();
		for (int i = 0; i < count; i++) {
			Optional<ModifierRoll> roll = rollOne(pool, rollsOn, taken, danger, random);
			if (roll.isEmpty()) {
				break;
			}
			rolls.add(roll.get());
			taken.add(roll.get().id());
		}
		return rolls;
	}

	/** One modifier picked by weight among those allowed for the type and not in {@code exclude}, or none left. */
	public static Optional<ModifierRoll> rollOne(Collection<ModifierDefinition> pool, String rollsOn, Set<String> exclude, double danger,
			RandomGenerator random) {
		List<ModifierDefinition> candidates = pool.stream()
				.filter(modifier -> modifier.enabled() && modifier.weight() > 0 && modifier.fromDanger() <= danger && modifier.rollsOn().contains(rollsOn)
						&& !exclude.contains(modifier.id()))
				.toList();
		if (candidates.isEmpty()) {
			return Optional.empty();
		}
		int pick = random.nextInt(candidates.stream().mapToInt(ModifierDefinition::weight).sum());
		int index = 0;
		while (pick >= candidates.get(index).weight()) {
			pick -= candidates.get(index).weight();
			index++;
		}
		ModifierDefinition modifier = candidates.get(index);
		return Optional.of(new ModifierRoll(modifier.id(), rollValue(modifier, danger, random)));
	}

	/** min + (max − min) × random(0.5 × danger, 0.5 + 0.5 × danger); whole numbers when the range is whole. */
	public static double rollValue(ModifierDefinition modifier, double danger, RandomGenerator random) {
		double fraction = 0.5 * Math.clamp(danger, 0, 1) + random.nextDouble() * 0.5;
		double value = modifier.min() + (modifier.max() - modifier.min()) * fraction;
		boolean whole = modifier.min() == Math.rint(modifier.min()) && modifier.max() == Math.rint(modifier.max());
		return whole ? Math.round(value) : Math.round(value * 100) / 100.0;
	}

	/**
	 * A modifier's lore phrase: its unit template with {@code {}} replaced by the value, as a percentage when the
	 * template has {@code {}%}: "+{}% Attack Speed" and 0.12 give "+12% Attack Speed".
	 */
	public static String format(double value, String template) {
		String number = template.contains("{}%") ? String.valueOf(Math.round(value * 100))
				: value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
		return template.replace("{}", number);
	}
}
