package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Armor values from armor.json and the attribute bonuses of Primordial enchantments. Values are written onto each
 * stack, not into the item's defaults, so vanilla clients see them in tooltips: a client only learns what differs
 * from its own defaults.
 */
public final class GearStats {
	public record Stats(double armor, double toughness, int durability) {
	}

	private GearStats() {
	}

	/**
	 * Writes the stack's attributes: its configured armor, toughness and durability, and its Primordial enchantments'
	 * bonuses. Attribute modifiers that others put on the stack stay.
	 */
	public static void apply(ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		Stats stats = PrimordialConfig.get().armor().get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		ItemAttributeModifiers vanilla = stack.getItem().components().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		ItemAttributeModifiers current = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
		List<ItemAttributeModifiers.Entry> enchanted = ItemModifiers.attributes(stack);
		boolean hadEnchanted = current.modifiers().stream().anyMatch(entry -> entry.modifier().id().getNamespace().equals(Primordial.MOD_ID));
		if (stats == null && enchanted.isEmpty() && !hadEnchanted) {
			return;
		}
		List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();
		for (ItemAttributeModifiers.Entry entry : vanilla.modifiers()) {
			AttributeModifier modifier = entry.modifier();
			if (stats != null && entry.attribute().equals(Attributes.ARMOR)) {
				entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR,
						new AttributeModifier(modifier.id(), stats.armor(), AttributeModifier.Operation.ADD_VALUE), entry.slot(), entry.display()));
				if (stats.toughness() > 0) {
					entries.add(new ItemAttributeModifiers.Entry(Attributes.ARMOR_TOUGHNESS,
							new AttributeModifier(modifier.id(), stats.toughness(), AttributeModifier.Operation.ADD_VALUE), entry.slot(), entry.display()));
				}
			} else if (stats == null || !entry.attribute().equals(Attributes.ARMOR_TOUGHNESS)) {
				entries.add(entry);
			}
		}
		entries.addAll(enchanted);
		Set<Identifier> vanillaIds = new HashSet<>();
		vanilla.modifiers().forEach(entry -> vanillaIds.add(entry.modifier().id()));
		current.modifiers().stream().filter(entry -> !vanillaIds.contains(entry.modifier().id())
				&& !entry.modifier().id().getNamespace().equals(Primordial.MOD_ID)).forEach(entries::add);
		ItemAttributeModifiers modifiers = new ItemAttributeModifiers(entries);
		if (!modifiers.equals(stack.get(DataComponents.ATTRIBUTE_MODIFIERS))) {
			stack.set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
		}
		if (stats != null && stack.getMaxDamage() != stats.durability()) {
			stack.set(DataComponents.MAX_DAMAGE, stats.durability());
		}
	}
}
