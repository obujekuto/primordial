package obujekuto.primordial.food;

import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.PatchedDataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Food restores what food.json (the Food sheet) gives it, on the server, so vanilla clients eat as usual. Foods
 * missing from the file keep vanilla values. Cake counts per slice under minecraft:cake.
 */
public final class Foods {
	private static final Set<Item> SOUPS = Set.of(Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.SUSPICIOUS_STEW);
	static final FoodProperties VANILLA_CAKE_SLICE = new FoodProperties(2, 0.4f, false);

	private Foods() {
	}

	/** Soups and stews stack to {@code soup_stack}, set on every stack because a vanilla client only knows the items' own size of 1. */
	public static void stackSoup(Holder<Item> item, PatchedDataComponentMap components) {
		if (SOUPS.contains(item.value())) {
			components.set(DataComponents.MAX_STACK_SIZE, PrimordialConfig.get().world().soupStack());
		}
	}

	/** What eating {@code item} restores: its food.json values, or {@code vanilla}. */
	public static FoodProperties of(Item item, FoodProperties vanilla) {
		FoodValues values = PrimordialConfig.get().food().get(BuiltInRegistries.ITEM.getKey(item).toString());
		return values == null ? vanilla : new FoodProperties(values.nutrition(), (float) values.saturation(), vanilla.canAlwaysEat());
	}

	static boolean isRebalanced(Item item) {
		return PrimordialConfig.get().food().containsKey(BuiltInRegistries.ITEM.getKey(item).toString());
	}

	/** Regeneration I for the food's regen seconds; a longer one already running stays. */
	public static void regen(Player player, Item item) {
		FoodValues values = PrimordialConfig.get().food().get(BuiltInRegistries.ITEM.getKey(item).toString());
		if (values != null && values.regenSeconds() > 0) {
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, values.regenSeconds() * 20, 0));
		}
	}
}
