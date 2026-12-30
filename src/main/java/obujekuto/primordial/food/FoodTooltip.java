package obujekuto.primordial.food;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.CakeBlock;

/**
 * Food tooltips show a row of hunger icons and a gold row of saturation icons, two points an icon. Only the copy sent
 * to clients has them, so the server's stacks stay plain: they stack as usual and follow food.json when it changes.
 * That copy also carries our FOOD values, which AppleSkin reads.
 */
public final class FoodTooltip {
	/** Marks our lore lines, so that they can be taken off the stacks creative clients send back. */
	private static final String MARKER = "primordial:food";

	private FoodTooltip() {
	}

	/** {@code stack} as clients see it: food gets a changed copy, anything else is returned as it is. */
	public static ItemStack shown(ItemStack stack) {
		FoodProperties vanilla = stack.is(Items.CAKE) ? Foods.VANILLA_CAKE_SLICE : stack.get(DataComponents.FOOD);
		if (vanilla == null) {
			return stack;
		}
		FoodProperties food = Foods.of(stack.getItem(), vanilla);
		String servings = stack.is(Items.CAKE) ? " ×" + (CakeBlock.MAX_BITES + 1) : "";
		List<Component> lines = new ArrayList<>();
		addRow(lines, food.nutrition(), "hunger", ChatFormatting.WHITE, servings);
		addRow(lines, food.saturation(), "saturation", ChatFormatting.YELLOW, servings);
		lines.addAll(stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		ItemStack shown = stack.copy();
		shown.set(DataComponents.LORE, new ItemLore(lines));
		if (stack.has(DataComponents.FOOD)) {
			shown.set(DataComponents.FOOD, food);
		}
		return shown;
	}

	/** Undoes {@link #shown} on a stack from a creative client. False if there was nothing to undo. */
	public static boolean strip(ItemStack stack) {
		ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
		List<Component> own = lore.lines().stream().filter(line -> !MARKER.equals(line.getStyle().getInsertion())).toList();
		if (own.size() == lore.lines().size()) {
			return false;
		}
		stack.set(DataComponents.LORE, new ItemLore(own));
		if (Foods.isRebalanced(stack.getItem())) {
			stack.set(DataComponents.FOOD, stack.getPrototype().get(DataComponents.FOOD));
		}
		return true;
	}

	/** Rounded to half an icon, but never to none. Narrators read the amount from the first icon's fallback. */
	private static void addRow(List<Component> lines, float points, String name, ChatFormatting tint, String servings) {
		if (points <= 0) {
			return;
		}
		int halves = Math.max(1, Math.round(points));
		MutableComponent row = Component.empty().withStyle(style -> style.withColor(tint).withItalic(false).withInsertion(MARKER));
		for (int i = 0; i < halves; i += 2) {
			Identifier sprite = Identifier.withDefaultNamespace(i + 1 < halves ? "hud/food_full" : "hud/food_half");
			row.append(Component.object(new AtlasSprite(AtlasIds.GUI, sprite), Component.literal(i == 0 ? halves + " " + name : "")));
		}
		if (!servings.isEmpty()) {
			row.append(Component.literal(servings).withStyle(ChatFormatting.GRAY));
		}
		lines.add(row);
	}
}
