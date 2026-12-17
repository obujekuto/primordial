package obujekuto.primordial.loot;

import java.util.Optional;
import java.util.Random;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.Rarity;

/**
 * Scrapping looted enchanted gear alone in a grindstone: the result is fragments of its tier's shard (a count seeded by
 * the item, so it doesn't change on re-insert), and taking them may also give a whole shard:
 * {@code rarity base + per modifier × enchantments + per level × item level}.
 */
public final class Scrapping {
	public record Scrap(Shard shard, int fragments, double wholeChance) {
	}

	private Scrapping() {
	}

	/** Whether the gear takes shards and scraps into fragments: only looted gear does, unless {@code scrap_looted_only} is off. */
	public static boolean takesShards(ItemStack gear) {
		return !PrimordialConfig.get().loot().scrapLootedOnly() || ItemData.get(gear).map(ItemData::looted).orElse(false);
	}

	/** What scrapping {@code input} gives, when it is looted enchanted gear and {@code other} is empty. */
	public static Optional<Scrap> of(ItemStack input, ItemStack other) {
		if (input.isEmpty() || !other.isEmpty() || input.isBroken() || ItemModifiers.type(input) == null || !takesShards(input)) {
			return Optional.empty();
		}
		int enchantments = ItemModifiers.enchantmentCount(input);
		int itemLevel = ItemData.get(input).orElse(ItemData.DEFAULT).itemLevel();
		return Shard.forRarity(Rarity.forEnchantments(enchantments)).map(shard -> {
			LootConfig.ShardValues values = PrimordialConfig.get().loot().shard(shard);
			Random random = new Random(ItemStack.hashItemAndComponents(input));
			int fragments = values.scrapFragmentsMin() + random.nextInt(Math.max(1, values.scrapFragmentsMax() - values.scrapFragmentsMin() + 1));
			double whole = values.wholeBase() + values.wholePerModifier() * enchantments + values.wholePerLevel() * itemLevel;
			return new Scrap(shard, fragments, whole);
		});
	}
}
