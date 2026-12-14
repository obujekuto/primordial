package obujekuto.primordial.hud;

import java.util.List;
import java.util.Map;

/**
 * Difficulty words put before zone names, from zone_names.json: one list per biome category, easiest first.
 * A zone's level picks the word, so "Lush Forest" is near spawn and "Corrupted Forest" is at the frontier.
 */
public record ZoneNames(Map<String, List<String>> words) {
	/** Biome categories, each with a biome tag primordial:zone_name/<category>. */
	public static final List<String> CATEGORIES = List.of("woodland", "wetland", "flatland", "arid", "cave", "ocean", "highland");

	/** The word for a zone whose levels center on {@code level}, or empty for a biome with no category. */
	public String adjective(String category, int level, int maxLevel) {
		List<String> list = words.get(category);
		if (list == null) {
			return "";
		}
		int tier = (int) ((long) (Math.clamp(level, 1, maxLevel) - 1) * list.size() / maxLevel);
		return list.get(tier);
	}
}
