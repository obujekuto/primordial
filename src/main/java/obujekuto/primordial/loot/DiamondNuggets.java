package obujekuto.primordial.loot;

import java.util.Optional;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.TooltipDisplay;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.Rarity;

/**
 * Diamond Nuggets: every diamond from loot (ores, chests, any loot table) drops as that many nuggets instead, and
 * nine nuggets craft into a diamond. A nugget is a cyan firework star marked in its Primordial data, so it never
 * works as a firework star.
 */
public final class DiamondNuggets {
	private static final String MARKER = "diamond_nugget";
	/** Vanilla's cyan firework color. */
	private static final int CYAN = 0x8FFFFF;
	private static final FireworkExplosion LOOK = new FireworkExplosion(FireworkExplosion.Shape.SMALL_BALL, IntList.of(CYAN), IntList.of(), false, false);

	private DiamondNuggets() {
	}

	public static void register() {
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			if (PrimordialConfig.get().systems().loot()) {
				drops.replaceAll(stack -> stack.is(Items.DIAMOND) ? nugget(stack.getCount()) : stack);
			}
		});
	}

	public static ItemStack nugget(int count) {
		ItemStack stack = new ItemStack(Items.FIREWORK_STAR, count);
		stack.set(DataComponents.ITEM_NAME, Component.literal("Diamond Nugget"));
		stack.set(DataComponents.FIREWORK_EXPLOSION, LOOK);
		stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.FIREWORK_EXPLOSION, true));
		ItemData.set(stack, new ItemData(Rarity.COMMON, false, Optional.of(MARKER)));
		return stack;
	}

	/** Nuggets made before the current look get it. */
	public static void refresh(ItemStack stack) {
		if (is(stack) && !LOOK.equals(stack.get(DataComponents.FIREWORK_EXPLOSION))) {
			stack.set(DataComponents.FIREWORK_EXPLOSION, LOOK);
		}
	}

	public static boolean is(ItemStack stack) {
		return !stack.isEmpty() && stack.is(Items.FIREWORK_STAR) && ItemData.get(stack).flatMap(ItemData::marker).filter(MARKER::equals).isPresent();
	}
}
