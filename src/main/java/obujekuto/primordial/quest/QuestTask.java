package obujekuto.primordial.quest;

import java.util.List;
import java.util.Locale;

/**
 * One task a profession can give, from quest_pool.json (the Quests sheet). {@code targets} are the ids that count:
 * entity types, items, blocks, biomes, effects or sheep colors, by {@link Type}. {@code with} is the splashed mob for
 * {@link Type#SPLASH} and the fewest levels spent for {@link Type#ENCHANT}. {@code text} is the lore line.
 */
public record QuestTask(String profession, Type type, List<String> targets, String with, int minLevel, int count, boolean scales,
		double reward, String text) {

	public enum Type {
		/** Kill a mob any way. */
		KILL,
		/** Kill a mob with an arrow. */
		KILL_BOW,
		/** Kill a mob in melee. */
		KILL_MELEE,
		/** Hit mobs ({@code with}) with a splash potion holding an effect. */
		SPLASH,
		/** Use an empty map in a biome. */
		MAP,
		/** Fish up an item. */
		FISH,
		/** Smelt an item down in a furnace, counted when its owner takes the output. */
		SMELT,
		/** Break a block without Silk Touch; crops only count fully grown. */
		BREAK,
		BREED,
		TAME,
		/** Build a golem or the Wither. */
		SUMMON,
		/** Cure a zombie villager. */
		CURE,
		/** Take a brewed potion holding an effect from a brewing stand. */
		BREW,
		/** Enchant an item at an enchanting table, spending at least {@code with} levels. */
		ENCHANT,
		/** Catch a mob in a bucket. */
		BUCKET,
		/** Shear a sheep of a color. */
		SHEAR;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}
}
