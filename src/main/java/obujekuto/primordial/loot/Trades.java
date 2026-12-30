package obujekuto.primordial.loot;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.enchanting.EnchantingConfig;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Sealing;

/**
 * Trades can't farm high ranks: villagers and wandering traders sell enchantments up to {@code trade_rank} at most. Smiths
 * sell gear plain, enchanted or sealed, by chance; sealed gear may have higher ranks, since they can't leave the item.
 */
public final class Trades {
	private static final Set<ResourceKey<VillagerProfession>> SMITHS = Set.of(VillagerProfession.ARMORER, VillagerProfession.TOOLSMITH, VillagerProfession.WEAPONSMITH);
	private static final Set<String> SMITH_GEAR = Set.of("sword", "axe", "spear", "pickaxe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots");
	/** What vanilla adds to an enchanted item's price in emeralds: the enchanting levels it rolled. */
	private static final int MIN_ENCHANTED_PRICE = 5;
	private static final int MAX_ENCHANTED_PRICE = 19;

	private Trades() {
	}

	/** Whether a smith is selling a weapon, tool or piece of armor, which {@link #smithGear} rolls anew. */
	public static boolean isSmithGear(Entity trader, MerchantOffer offer) {
		String type = ItemModifiers.type(offer.getResult());
		return type != null && SMITH_GEAR.contains(type) && trader instanceof Villager villager
				&& villager.getVillagerData().profession().unwrapKey().filter(SMITHS::contains).isPresent() && offer.getItemCostA().item().value() == Items.EMERALD;
	}

	/** A smith's gear offer, plain, enchanted or sealed. {@code emeralds} is the plain item's price. */
	public static MerchantOffer smithGear(MerchantOffer offer, int emeralds, HolderLookup.Provider registries, RandomGenerator random) {
		LootConfig loot = PrimordialConfig.get().loot();
		EnchantingConfig enchanting = PrimordialConfig.get().enchanting();
		ItemStack gear = new ItemStack(offer.getResult().getItem());
		double roll = random.nextDouble();
		boolean sealed = roll < loot.smithSealedChance();
		boolean enchanted = !sealed && roll < loot.smithSealedChance() + loot.smithEnchantedChance();
		int price = sealed || enchanted ? emeralds + random.nextInt(MIN_ENCHANTED_PRICE, MAX_ENCHANTED_PRICE + 1) : emeralds;
		if (enchanted) {
			int ranks = random.nextInt(enchanting.smithMinRanks(), enchanting.smithMaxRanks() + 1);
			ItemModifiers.enchant(gear, ranks, enchanting.tradeRank(), registries, random);
		} else if (sealed) {
			boolean diamond = BuiltInRegistries.ITEM.getKey(gear.getItem()).getPath().startsWith("diamond_");
			int ranks = diamond ? random.nextInt(enchanting.sealedSmithDiamondMinRanks(), enchanting.sealedSmithDiamondMaxRanks() + 1)
					: random.nextInt(enchanting.sealedSmithMinRanks(), enchanting.sealedSmithMaxRanks() + 1);
			ItemModifiers.enchant(gear, ranks, enchanting.sealedTopRank(), registries, random);
			Sealing.seal(gear, registries);
		}
		MerchantOffer priced = NuggetEconomy.adjust(new MerchantOffer(new ItemCost(Items.EMERALD, price), offer.getItemCostB(), gear, offer.getUses(),
				offer.getMaxUses(), offer.getXp(), offer.getPriceMultiplier(), offer.getDemand()));
		if (!sealed) {
			return cap(priced);
		}
		return new MerchantOffer(new ItemCost(Items.EMERALD, Math.min(64, (int) Math.ceil(priced.getItemCostA().count() * loot.sealedPrice()))),
				priced.getItemCostB().map(diamonds -> new ItemCost(diamonds.item(), diamonds.count() * 2, diamonds.components())), gear, 0, 1,
				priced.getXp(), priced.getPriceMultiplier(), priced.getDemand());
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
