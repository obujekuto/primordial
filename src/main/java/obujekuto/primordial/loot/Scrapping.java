package obujekuto.primordial.loot;

import java.util.Optional;
import java.util.Random;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;

/**
 * Scrapping modified gear alone in a grindstone: the result is fragments of its tier's shard (a count seeded by
 * the item, so it doesn't change on re-insert), and taking them may also give a whole shard:
 * {@code rarity base + per modifier × modifiers + per level × item level}.
 */
public final class Scrapping {
	public record Scrap(Shard shard, int fragments, double wholeChance) {
	}

	private Scrapping() {
	}

	/** What scrapping {@code input} gives, when it is modified gear and {@code other} is empty. */
	public static Optional<Scrap> of(ItemStack input, ItemStack other) {
		if (input.isEmpty() || !other.isEmpty() || input.isBroken()) {
			return Optional.empty();
		}
		return ItemData.get(input).filter(data -> !data.modifiers().isEmpty() && data.shard().isEmpty())
				.flatMap(data -> Shard.forRarity(data.rarity()).map(shard -> {
					LootConfig.ShardValues values = PrimordialConfig.get().loot().shard(shard);
					Random random = new Random(ItemStack.hashItemAndComponents(input));
					int fragments = values.scrapFragmentsMin() + random.nextInt(Math.max(1, values.scrapFragmentsMax() - values.scrapFragmentsMin() + 1));
					double whole = values.wholeBase() + values.wholePerModifier() * data.modifiers().size() + values.wholePerLevel() * data.itemLevel();
					return new Scrap(shard, fragments, whole);
				}));
	}
}
