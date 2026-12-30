package obujekuto.primordial.enchanting;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Sealing;

/** The grindstone removes one enchantment: the first in the tooltip in its top slot, the last in its bottom slot. Curses stay. */
public final class Disenchanting {
	private Disenchanting() {
	}

	/** The item without that enchantment, or empty when it has none to remove. */
	public static ItemStack result(ItemStack stack, boolean top, HolderLookup.Provider registries) {
		List<Holder<Enchantment>> listed = listed(stack, registries);
		if (listed.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack result = stack.copy();
		Holder<Enchantment> removed = top ? listed.getFirst() : listed.getLast();
		if (EnchantmentHelper.updateEnchantments(result, enchantments -> enchantments.set(removed, 0)).isEmpty() && stack.is(Items.ENCHANTED_BOOK)) {
			return new ItemStack(Items.BOOK);
		}
		ItemModifiers.refresh(result);
		return result;
	}

	/** The item with only the enchantment that is removed, which vanilla works out the XP from. Sealed items give none. */
	public static ItemStack paidFor(ItemStack stack, boolean top, HolderLookup.Provider registries) {
		List<Holder<Enchantment>> listed = listed(stack, registries);
		if (listed.isEmpty() || Sealing.isSealed(stack)) {
			return ItemStack.EMPTY;
		}
		ItemStack paid = stack.copy();
		Holder<Enchantment> removed = top ? listed.getFirst() : listed.getLast();
		EnchantmentHelper.updateEnchantments(paid, enchantments -> enchantments.removeIf(enchantment -> !enchantment.equals(removed)));
		return paid;
	}

	/** The item's enchantments but curses, in the order the client's tooltip lists them. */
	private static List<Holder<Enchantment>> listed(ItemStack stack, HolderLookup.Provider registries) {
		var held = EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet();
		var order = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.TOOLTIP_ORDER);
		return Stream.concat(order.stream().filter(held::contains), held.stream().filter(enchantment -> !order.contains(enchantment)))
				.filter(enchantment -> !enchantment.is(EnchantmentTags.CURSE)).toList();
	}
}
