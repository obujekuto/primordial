package obujekuto.primordial.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import obujekuto.primordial.core.data.ItemData;

/**
 * Items at 0 durability stay as Broken items instead of disappearing. Broken items get a red [Broken] name tag
 * and a lore line, lose their tool and shield components (so vanilla clients mine with them like a bare hand and
 * can't block), and give no attributes or enchantment effects. Everything is restored when the item is repaired above 0.
 */
public final class BrokenItems {
	static final Component TAG = Component.literal("[Broken] ").withStyle(ChatFormatting.RED);
	static final Component LORE = Component.literal("Repair to use").withStyle(style -> style.withColor(ChatFormatting.RED).withItalic(false));

	/** Components a Broken item loses; they come back from the item's defaults on repair. */
	private static final List<DataComponentType<?>> DISABLED = List.of(DataComponents.TOOL, DataComponents.BLOCKS_ATTACKS);

	private BrokenItems() {
	}

	/** Brings the stack's Broken decorations in line with its durability. Called whenever its damage changes. */
	public static void update(ItemStack stack) {
		ItemData data = ItemData.get(stack).orElse(ItemData.DEFAULT);
		boolean broken = stack.isBroken();
		if (broken == data.broken()) {
			return;
		}
		ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
		if (broken) {
			Component name = stack.get(DataComponents.CUSTOM_NAME);
			if (name != null) {
				stack.set(DataComponents.CUSTOM_NAME, Component.empty().append(TAG).append(name));
			} else {
				stack.set(DataComponents.ITEM_NAME, Component.empty().append(TAG).append(stack.getItemName()));
			}
			stack.set(DataComponents.LORE, lore.withLineAdded(LORE));
			DISABLED.forEach(stack::remove);
			ItemData.set(stack, new ItemData(data.rarity(), data.itemLevel(), true, data.shard(), data.pendingShard()));
			return;
		}
		Component name = stack.get(DataComponents.CUSTOM_NAME);
		if (name != null && name.getSiblings().size() == 2 && name.getSiblings().getFirst().equals(TAG)) {
			stack.set(DataComponents.CUSTOM_NAME, name.getSiblings().get(1));
		}
		stack.set(DataComponents.ITEM_NAME, stack.getPrototype().get(DataComponents.ITEM_NAME));
		List<Component> lines = lore.lines().stream().filter(line -> !line.equals(LORE)).toList();
		stack.set(DataComponents.LORE, lines.isEmpty() ? stack.getPrototype().get(DataComponents.LORE) : new ItemLore(lines));
		DISABLED.forEach(type -> restore(stack, type));
		ItemData repaired = new ItemData(data.rarity(), data.itemLevel(), false, data.shard(), data.pendingShard());
		if (repaired.equals(ItemData.DEFAULT)) {
			ItemData.remove(stack);
		} else {
			ItemData.set(stack, repaired);
		}
		if (ItemModifiers.type(stack) != null) {
			ItemModifiers.draw(stack);
		}
	}

	private static <T> void restore(ItemStack stack, DataComponentType<T> type) {
		stack.set(type, stack.getPrototype().get(type));
	}
}
