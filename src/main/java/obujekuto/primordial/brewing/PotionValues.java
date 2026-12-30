package obujekuto.primordial.brewing;

import java.util.List;

/**
 * One potion's entry in potions.json.
 *
 * @param ingredient item id that brews it
 * @param from       what it is brewed from: "water", or ids of other potions, whose rank and duration it keeps
 * @param strengths  strength at ranks I, II and III; empty where the game or the potion's rank alone sets it
 */
public record PotionValues(String ingredient, List<String> from, Length length, List<Double> strengths, double cooldownSeconds) {
	public enum Length {
		LONG, SHORT, INSTANT
	}

	/** Strength at an effect amplifier; past rank III it keeps rising by the last step. */
	public double strength(int amplifier) {
		return amplifier < 3 ? strengths.get(Math.max(0, amplifier)) : strengths.get(2) + (strengths.get(2) - strengths.get(1)) * (amplifier - 2);
	}
}
