package obujekuto.primordial.quest;

import java.util.List;
import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.Primordial;

/**
 * One task a profession can give, from quest_pool.json (the Quests sheet). {@code choices} are the targets that
 * count, each a list of ids counting as one target: entity types, items, blocks, #tags, biomes, structures,
 * dimensions, effects, potions, sheep colors or Y levels, by {@link Type}; "*" counts anything. {@code picks} is how
 * many choices one Quest Book asks for, picked when the book is made (0 = any choice counts). {@code counts} is one number
 * for all of them together, or one per choice, which makes every picked choice an objective of its own. {@code chance} is how likely
 * a book of its profession and difficulty holds it, against the others'. {@code with} is an extra condition, by type. {@code text} is the lore line and {@code story} the villager's
 * words in the book; {target} in either becomes the picked choice's name.
 */
public record QuestTask(String profession, Type type, List<List<String>> choices, int picks, String with, double chance, List<Integer> counts,
		double reward, String text, String story) {

	public enum Type {
		/** Kill a mob any way; with captain, untamed, killer, rare, epic or legendary. */
		KILL,
		/** Kill a mob with an arrow. */
		KILL_BOW,
		/** Kill a mob in melee. */
		KILL_MELEE,
		/** Kill a mob with an arrow from at least {@code with} blocks away. */
		KILL_BOW_DISTANCE,
		/** Hit mobs ({@code with}) with a splash potion holding an effect. */
		SPLASH,
		/** Use an empty map in a biome. */
		MAP,
		/** Fish up an item or a fishing category (junk, treasure); with raining or winter. */
		FISH,
		/** Smelt an item down in a furnace, counted when its owner takes the output. */
		SMELT,
		/** Break a block without Silk Touch; crops only count fully grown; with winter. */
		BREAK,
		BREED,
		TAME,
		/** Build a golem or the Wither. */
		SUMMON,
		/** Cure a zombie villager. */
		CURE,
		/** Take a brewed potion from a brewing stand; targets are potions or effects. */
		BREW,
		/** Enchant an item at an enchanting table, spending at least {@code with} levels. */
		ENCHANT,
		/** Catch a mob in a bucket. */
		BUCKET,
		/** Shear a sheep of a color. */
		SHEAR,
		/** Enter a structure (each one counts once) or a dimension. */
		VISIT,
		/** Win a raid. */
		RAID,
		/** Stop an attack with a raised shield; targets are what hit it ("*" for anything). */
		BLOCK,
		/** Destroy an entity; with natural = End crystals on the End pillars only. */
		DESTROY,
		/** Charge a respawn anchor. */
		ACTIVATE,
		/** Use an item on a block. */
		USE,
		/** Place a block. */
		PLACE,
		/** Feed a mob. */
		FEED,
		/** Blocks swum; with an effect the swimmer must have. */
		SWIM_DISTANCE,
		/** Blocks ridden on a mob. */
		RIDE_DISTANCE,
		/** Blocks walked, sprinted or swum. */
		TRAVEL_DISTANCE,
		/** Reach a Y level: at or below a target under sea level, at or above one over it. */
		REACH_Y,
		/** Hit the center of a target block. */
		HIT_TARGET,
		/** Brush a suspicious block until its item comes out. */
		BRUSH,
		/** Unlock a trial vault. */
		OPEN,
		/** Clear a trial spawner's waves. */
		TRIAL,
		/** Land a critical hit. */
		CRITICAL_HIT,
		/** Finish a villager trade. */
		TRADE,
		/** Repair an item at an anvil. */
		REPAIR,
		/** Apply an armor trim at a smithing table. */
		TRIM,
		/** Make a netherite upgrade at a smithing table. */
		SMITH,
		/** Put an item in a composter. */
		COMPOST,
		/** Craft an item. */
		CRAFT,
		/** Dye leather armor in a crafting grid, or a sheep. */
		DYE,
		/** Take a patterned banner from a loom. */
		LOOM,
		/** Take an item from a stonecutter. */
		STONECUT,
		/** Seconds with the body Comfortable while the outside is extreme; with cold or hot. */
		ENDURE;

		public String key() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Every id of every choice. */
	public List<String> targets() {
		return choices.stream().flatMap(List::stream).toList();
	}

	/** This task with only the picked choices; with no picks, every choice. */
	public QuestTask narrow(List<Integer> picked) {
		if (picked.isEmpty()) {
			return this;
		}
		return new QuestTask(profession, type, picked.stream().filter(i -> i < choices.size()).map(choices::get).toList(), 0, with, chance,
				counts, reward, text, story);
	}

	/** Whether every choice is its own objective with its own count. */
	public boolean mixed() {
		return counts.size() > 1;
	}

	/** Whether an id counts: listed, or the task takes anything ("*"). */
	public boolean has(String id) {
		return targets().contains("*") || targets().contains(id);
	}

	public boolean has(ItemStack stack) {
		return has(stack.typeHolder().getRegisteredName()) || tagged(stack.typeHolder(), Registries.ITEM);
	}

	public boolean has(BlockState state) {
		return has(state.typeHolder().getRegisteredName()) || tagged(state.typeHolder(), Registries.BLOCK);
	}

	public boolean has(Entity entity) {
		return has(entity.typeHolder().getRegisteredName()) || tagged(entity.typeHolder(), Registries.ENTITY_TYPE);
	}

	/** Whether a #tag target holds the thing. A tag without a namespace is primordial's, else vanilla's. */
	private <T> boolean tagged(Holder<T> holder, ResourceKey<? extends net.minecraft.core.Registry<T>> registry) {
		for (String target : targets()) {
			if (!target.startsWith("#")) {
				continue;
			}
			String tag = target.substring(1);
			if (tag.contains(":") ? holder.is(TagKey.create(registry, Identifier.parse(tag)))
					: holder.is(TagKey.create(registry, Primordial.id(tag))) || holder.is(TagKey.create(registry, Identifier.withDefaultNamespace(tag)))) {
				return true;
			}
		}
		return false;
	}
}
