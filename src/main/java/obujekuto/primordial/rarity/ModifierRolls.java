package obujekuto.primordial.rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.ToIntFunction;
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
			MobModifier picked = pick(candidates, MobModifier::weight, random);
			candidates.remove(picked);
			rolls.add(picked.id());
		}
		return rolls;
	}

	/** One of the candidates, each as likely as its weight; at least one must weigh more than 0. */
	public static <T> T pick(List<T> candidates, ToIntFunction<T> weight, RandomGenerator random) {
		int left = random.nextInt(candidates.stream().mapToInt(weight).sum());
		int index = 0;
		while (left >= weight.applyAsInt(candidates.get(index))) {
			left -= weight.applyAsInt(candidates.get(index));
			index++;
		}
		return candidates.get(index);
	}

	/**
	 * A modifier's lore phrase: its unit template with {@code {}} replaced by the value, as a percentage when the
	 * template has {@code {}%}: "+{}% Attack Speed" and 0.12 give "+12% Attack Speed". At most one decimal
	 * on percentages, two on the rest.
	 */
	public static String format(double value, String template) {
		double shown = template.contains("{}%") ? Math.round(value * 1000) / 10.0 : Math.round(value * 100) / 100.0;
		return template.replace("{}", shown == Math.rint(shown) ? String.valueOf((long) shown) : String.valueOf(shown));
	}
}
