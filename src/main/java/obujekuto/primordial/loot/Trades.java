package obujekuto.primordial.loot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemModifiers;

/**
 * Trades can't farm high ranks. Villagers and wandering traders sell enchantments at their vanilla ranks at most
 * (Primordial ones up to {@code trade_rank}), and a villager that loses its job before trading gets the same offers
 * back when it takes that job again, so breaking and replacing its workstation doesn't reroll them.
 */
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

	/** Keeps a villager's offers when it loses its job, so the same job brings them back. */
	public static void keep(Villager villager, Holder<VillagerProfession> job, MerchantOffers offers) {
		if (offers == null || offers.isEmpty() || job.is(VillagerProfession.NONE)) {
			return;
		}
		Map<String, MerchantOffers> kept = new HashMap<>(villager.getAttachedOrElse(PrimordialData.KEPT_OFFERS, Map.of()));
		kept.put(key(job), offers.copy());
		villager.setAttached(PrimordialData.KEPT_OFFERS, kept);
	}

	/** The offers a villager kept for this job, if any; they're handed back once. */
	public static MerchantOffers restore(Villager villager, Holder<VillagerProfession> job) {
		Map<String, MerchantOffers> kept = villager.getAttached(PrimordialData.KEPT_OFFERS);
		if (kept == null || !kept.containsKey(key(job))) {
			return null;
		}
		Map<String, MerchantOffers> left = new HashMap<>(kept);
		MerchantOffers offers = left.remove(key(job));
		villager.setAttached(PrimordialData.KEPT_OFFERS, left.isEmpty() ? null : left);
		return offers;
	}

	private static String key(Holder<VillagerProfession> job) {
		return BuiltInRegistries.VILLAGER_PROFESSION.getKey(job.value()).toString();
	}
}
