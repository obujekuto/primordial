package obujekuto.primordial.loot;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.Holder;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import obujekuto.primordial.item.ItemModifiers;

/** Trades can't farm high ranks: villagers and wandering traders sell enchantments up to {@code trade_rank} at most. */
public final class Trades {
	private Trades() {
	}

	/** Lowers the enchantments of a freshly rolled offer to what traders sell; a one-enchantment book is repriced as vanilla prices its rank. */
	public static MerchantOffer cap(MerchantOffer offer) {
		ItemStack result = offer.getResult();
		ItemEnchantments before = EnchantmentHelper.getEnchantmentsForCrafting(result);
		boolean[] lowered = {false};
		EnchantmentHelper.updateEnchantments(result, enchantments -> {
			for (Holder<Enchantment> enchantment : List.copyOf(enchantments.keySet())) {
				int top = ItemModifiers.tradeTop(enchantment);
				if (enchantments.getLevel(enchantment) > top) {
					enchantments.set(enchantment, top);
					lowered[0] = true;
				}
			}
		});
		if (!lowered[0]) {
			return offer;
		}
		ItemModifiers.draw(result);
		if (!result.is(Items.ENCHANTED_BOOK) || before.size() != 1 || !offer.getItemCostA().item().value().equals(Items.EMERALD)) {
			return offer;
		}
		// vanilla's book price: 2 + random(5 + 10 × rank) + 3 × rank emeralds, doubled for treasure enchantments
		Holder<Enchantment> enchantment = before.keySet().iterator().next();
		int rank = ItemModifiers.tradeTop(enchantment);
		int price = 2 + ThreadLocalRandom.current().nextInt(5 + 10 * rank) + 3 * rank;
		if (enchantment.is(EnchantmentTags.DOUBLE_TRADE_PRICE)) {
			price *= 2;
		}
		return new MerchantOffer(new ItemCost(Items.EMERALD, Math.min(64, price)), offer.getItemCostB(), result, offer.getUses(), offer.getMaxUses(),
				offer.getXp(), offer.getPriceMultiplier(), offer.getDemand());
	}
}
