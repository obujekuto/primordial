package obujekuto.primordial.loot;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponentExactPredicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * With {@code ore_nuggets}, the ways around nine-times-dearer iron and diamonds follow suit: iron golems drop
 * nuggets, smiths buy iron and Diamond Nuggets instead of ingots and diamonds, iron gear costs three times the
 * emeralds, and enchanted diamond gear also costs diamonds.
 */
public final class NuggetEconomy {
	private static final Set<Item> IRON_GEAR = Set.of(Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.IRON_SHOVEL, Items.IRON_HOE,
			Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
	private static final Map<Item, Integer> DIAMONDS_FOR_GEAR = Map.of(Items.DIAMOND_CHESTPLATE, 2, Items.DIAMOND_LEGGINGS, 2,
			Items.DIAMOND_PICKAXE, 2, Items.DIAMOND_AXE, 2, Items.DIAMOND_HELMET, 1, Items.DIAMOND_BOOTS, 1, Items.DIAMOND_SWORD, 1,
			Items.DIAMOND_SHOVEL, 1, Items.DIAMOND_HOE, 1);
	private static final int IRON_GEAR_PRICE = 3;

	private NuggetEconomy() {
	}

	/** Whether ores smelt into nuggets and the prices that follow apply. */
	public static boolean active() {
		return PrimordialConfig.get().systems().loot() && PrimordialConfig.get().loot().oreNuggets();
	}

	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (active() && context.getOptional(LootContextParams.THIS_ENTITY) instanceof IronGolem) {
				drops.replaceAll(stack -> stack.is(Items.IRON_INGOT) ? new ItemStack(Items.IRON_NUGGET, stack.getCount()) : stack);
			}
		});
	}

	/** A new trade offer, adjusted as above. */
	public static MerchantOffer adjust(MerchantOffer offer) {
		if (!active()) {
			return offer;
		}
		ItemCost costA = offer.getItemCostA();
		Optional<ItemCost> costB = offer.getItemCostB();
		Item result = offer.getResult().getItem();
		if (costA.item().value() == Items.IRON_INGOT) {
			costA = new ItemCost(Items.IRON_NUGGET, costA.count());
		} else if (costA.item().value() == Items.DIAMOND) {
			ItemStack nugget = DiamondNuggets.nugget(costA.count());
			costA = new ItemCost(nugget.typeHolder(), costA.count(), DataComponentExactPredicate.someOf(nugget.getComponents(), DataComponents.CUSTOM_DATA), nugget);
		} else if (costA.item().value() == Items.EMERALD && IRON_GEAR.contains(result)) {
			costA = new ItemCost(Items.EMERALD, Math.min(64, costA.count() * IRON_GEAR_PRICE));
		} else if (costA.item().value() == Items.EMERALD && costB.isEmpty() && DIAMONDS_FOR_GEAR.containsKey(result)) {
			costB = Optional.of(new ItemCost(Items.DIAMOND, DIAMONDS_FOR_GEAR.get(result)));
		} else {
			return offer;
		}
		return new MerchantOffer(costA, costB, offer.getResult(), offer.getUses(), offer.getMaxUses(), offer.getXp(), offer.getPriceMultiplier(),
				offer.getDemand());
	}
}
