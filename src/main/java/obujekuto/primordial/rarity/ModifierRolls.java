package obujekuto.primordial.rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;

/** Rolling mob modifiers from a pool. */
public final class ModifierRolls {
	private ModifierRolls() {
	}

	/**
	 * Up to {@code count} different modifiers for the mob, picked by weight among the enabled ones that roll at this
	 * {@code danger} (0 to 1); fewer when the mob allows fewer.
	 */
	public static List<String> roll(Collection<MobModifier> pool, String mob, int count, double danger, RandomGenerator random) {
		List<MobModifier> candidates = new ArrayList<>(pool.stream()
				.filter(modifier -> modifier.enabled() && modifier.weight() > 0 && modifier.fromDanger() <= danger && modifier.mobs().contains(mob))
				.toList());
		List<String> rolls = new ArrayList<>();
		while (rolls.size() < count && !candidates.isEmpty()) {
			int pick = random.nextInt(candidates.stream().mapToInt(MobModifier::weight).sum());
			int index = 0;
			while (pick >= candidates.get(index).weight()) {
				pick -= candidates.get(index).weight();
				index++;
			}
			rolls.add(candidates.remove(index).id());
		}
		return rolls;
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
