package obujekuto.primordial.food;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Food restores what food.json (the Food sheet) gives it, on the server, so vanilla clients eat as usual. Foods
 * missing from the file keep vanilla values. Cake counts per slice under minecraft:cake.
 */
public final class Foods {
	private Foods() {
	}

	/** What eating {@code item} restores: its food.json values, or {@code vanilla}. */
	public static FoodProperties of(Item item, FoodProperties vanilla) {
		FoodValues values = PrimordialConfig.get().food().get(BuiltInRegistries.ITEM.getKey(item).toString());
		return values == null ? vanilla : new FoodProperties(values.nutrition(), (float) values.saturation(), vanilla.canAlwaysEat());
	}

	/** Regeneration I for the food's regen seconds; a longer one already running stays. */
	public static void regen(Player player, Item item) {
		FoodValues values = PrimordialConfig.get().food().get(BuiltInRegistries.ITEM.getKey(item).toString());
		if (values != null && values.regenSeconds() > 0) {
			player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, values.regenSeconds() * 20, 0));
		}
	}
}
