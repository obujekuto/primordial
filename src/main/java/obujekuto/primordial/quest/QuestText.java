package obujekuto.primordial.quest;

import java.util.Locale;

/** Puts a target's name into a quest's lore text: "Shoot down {target}" becomes "Shoot down skeletons". Free of Minecraft so it can be unit tested. */
public final class QuestText {
	private static final String TARGET = "{target}";

	private QuestText() {
	}

	/**
	 * {@code text} with {target} replaced by {@code name} in lowercase: plural when {@code plural} and the target isn't
	 * after "a", "an" or "the"; "a" and "an" fixed to the name; a word the text already says right before the target
	 * left out of the name ("Cook raw {target}" with "Raw Beef" is "Cook raw beef").
	 */
	public static String fill(String text, String name, boolean plural) {
		int at = text.indexOf(TARGET);
		if (at < 0) {
			return text;
		}
		String before = text.substring(0, at);
		String after = text.substring(at + TARGET.length());
		String lower = name.toLowerCase(Locale.ROOT);
		String[] words = before.trim().split(" ");
		String previous = words[words.length - 1].toLowerCase(Locale.ROOT);
		if (lower.startsWith(previous + " ")) {
			lower = lower.substring(previous.length() + 1);
		}
		boolean vowel = !lower.isEmpty() && "aeiou".indexOf(lower.charAt(0)) >= 0;
		if (previous.equals("a") || previous.equals("an")) {
			before = before.substring(0, before.lastIndexOf(words[words.length - 1])) + (vowel ? "an " : "a ");
		} else if (plural && !previous.equals("the")) {
			lower = plural(lower);
		}
		return before + lower + after;
	}

	/** English plural of a lowercase name; names that are already plural or uncountable stay. */
	static String plural(String name) {
		if (name.endsWith("s") || name.endsWith("sheep") || name.endsWith("fish") || name.endsWith("cod") || name.endsWith("salmon")
				|| name.endsWith("armor") || name.equals("raw beef") || name.equals("beef") || name.equals("mutton") || name.equals("copper") ||
				name.endsWith("deepslate") || name.equals("anything")) {
			return name;
		}
		if (name.endsWith("man")) {
			return name.substring(0, name.length() - 3) + "men";
		}
		if (name.endsWith("wolf") || name.endsWith("shelf")) {
			return name.substring(0, name.length() - 1) + "ves";
		}
		if (name.endsWith("y") && name.length() > 1 && "aeiou".indexOf(name.charAt(name.length() - 2)) < 0) {
			return name.substring(0, name.length() - 1) + "ies";
		}
		if (name.endsWith("x") || name.endsWith("ch") || name.endsWith("sh")) {
			return name + "es";
		}
		return name + "s";
	}
}
