package obujekuto.primordial.enchanting;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import obujekuto.primordial.core.config.PrimordialConfig;

/** What the enchanting table gives: the price in levels buys ranks, split over a few enchantments. */
public final class TableOffers {
	/** The ranks a price buys vary by up to this share. */
	private static final double SPREAD = 0.15;

	private TableOffers() {
	}

	/**
	 *  @param row 0 to 2 from the top; it limits how high one enchantment's rank can be
	 *  @param luck the player's, which buys a few more ranks for the price */
	public static List<EnchantmentInstance> roll(RandomSource random, ItemStack stack, int row, int price, double luck, Stream<Holder<Enchantment>> source) {
		EnchantingConfig config = PrimordialConfig.get().enchanting();
		int highest = switch (row) {
			case 0 -> config.tableTopRank();
			case 1 -> config.tableMiddleRank();
			default -> config.tableBottomRank();
		};
		double bonus = 1 + stack.get(DataComponents.ENCHANTABLE).value() * config.tableEnchantabilityBonus();
		double spread = 1 + (random.nextDouble() + random.nextDouble() - 1) * SPREAD;
		int ranks = Math.max(1, (int) Math.round(price / config.tableLevelsPerRank() * bonus * spread * (1 + luck * PrimordialConfig.get().brewing().luckTableRanks())));
		// enough enchantments to hold the ranks, most of them one below the highest rank
		int count = Math.max(Math.ceilDiv(ranks, highest), Math.round((float) ranks / Math.max(1, highest - 1)));

		boolean book = stack.is(Items.BOOK);
		List<Holder<Enchantment>> pool = new ArrayList<>(source.filter(enchantment -> book || stack.canBeEnchantedWith(enchantment, EnchantingContext.PRIMARY)).toList());
		List<EnchantmentInstance> results = new ArrayList<>();
		while (results.size() < Math.min(count, config.maxEnchantments()) && !pool.isEmpty()) {
			Holder<Enchantment> picked = WeightedRandom.getRandomItem(random, pool, enchantment -> enchantment.value().getWeight()).orElseThrow();
			results.add(new EnchantmentInstance(picked, 1));
			pool.removeIf(other -> !Enchantment.areCompatible(picked, other));
		}
		for (int left = ranks - results.size(); left > 0; left--) {
			List<Integer> raisable = new ArrayList<>();
			for (int i = 0; i < results.size(); i++) {
				if (results.get(i).level() < Math.min(highest, results.get(i).enchantment().value().getMaxLevel())) {
					raisable.add(i);
				}
			}
			if (raisable.isEmpty()) {
				break;
			}
			int raised = raisable.get(random.nextInt(raisable.size()));
			results.set(raised, new EnchantmentInstance(results.get(raised).enchantment(), results.get(raised).level() + 1));
		}
		return results;
	}
}
