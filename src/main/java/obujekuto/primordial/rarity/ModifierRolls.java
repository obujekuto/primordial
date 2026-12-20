package obujekuto.primordial.rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/** Rolling mob modifiers from a pool, with ranks from the area's danger. */
public final class ModifierRolls {
	/** Mob modifiers have ranks I–X. */
	public static final int RANKS = 10;
	private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private ModifierRolls() {
	}

	/**
	 * Rolls modifiers for an item type or mob: as many as the rarity allows (fewer when the type has fewer compatible
	 * modifiers), never the same one twice, picked by weight. {@code danger} (0 to 1) decides which modifiers can
	 * roll and their ranks.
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
		return Optional.of(ranked(modifier, danger, random));
	}

	/** The modifier at a rank rolled for the danger, with that rank's value. */
	public static ModifierRoll ranked(ModifierDefinition modifier, double danger, RandomGenerator random) {
		int rank = rollRank(modifier, danger, random);
		return new ModifierRoll(modifier.id(), modifier.value(rank, RANKS), rank);
	}

	/**
	 * About 1 + 9 × danger, give or take 1, between I and X; never below the rank the modifier's From danger gives,
	 * so a modifier that waits for danger starts strong.
	 */
	public static int rollRank(ModifierDefinition modifier, double danger, RandomGenerator random) {
		int lowest = rankAt(modifier.fromDanger());
		return Math.clamp(rankAt(danger) + random.nextInt(-1, 2), lowest, RANKS);
	}

	private static int rankAt(double danger) {
		return (int) Math.round(1 + (RANKS - 1) * Math.clamp(danger, 0, 1));
	}

	/** A rank in Roman numerals, I to X. */
	public static String roman(int rank) {
		return ROMAN[Math.clamp(rank, 1, RANKS) - 1];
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
