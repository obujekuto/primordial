package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Armor values from armor.json. They are written onto each stack, not into the item's defaults, so vanilla clients
 * see them in tooltips: a client only learns what differs from its own defaults.
 */
public final class ArmorStats {
	public record Stats(double armor, double toughness, int durability) {
	}

	private ArmorStats() {
	}

	/** Loot (chests, mob drops) comes out with its armor values already written. */
	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> drops.forEach(ArmorStats::apply));
	}

	/** Gives the stack its configured armor, toughness and durability, if its item has an entry. */
	public static void apply(ItemStack stack) {
		Stats stats = stack.isEmpty() ? null : PrimordialConfig.get().armor().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		if (stats == null) {
			return;
		}
		ItemAttributeModifiers vanilla = stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		ItemAttributeModifiers.Entry armor = null;
		for (ItemAttributeModifiers.Entry entry : vanilla.modifiers()) {
			if (entry.attribute().equals(Attributes.ARMOR)) {
				armor = entry;
			} else if (!entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
				entries.add(entry);
			}
		}
		if (armor == null) {
			return;
		}
		entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR,
				new AttributeModifier(armor.modifier().id(), stats.armor(), AttributeModifier.Operation.ADD_VALUE), armor.slot(), armor.display()));
		if (stats.toughness() > 0) {
			entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR_TOUGHNESS,
					new AttributeModifier(armor.modifier().id(), stats.toughness(), AttributeModifier.Operation.ADD_VALUE), armor.slot(), armor.display()));
		}
		ItemAttributeModifiers modifiers = new ItemAttributeModifiers(entries);
		if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
		}
		if (stack.getMaxDamage() != stats.durability()) {
			stack.set(DataComponents.MAX_DAMAGE, stats.durability());
		}
	}
}
