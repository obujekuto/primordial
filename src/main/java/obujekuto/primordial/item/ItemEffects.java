package obujekuto.primordial.item;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.ModifierRoll;

/** The item modifiers that act on hit: vanilla effects, Freezing and lifesteal. */
public final class ItemEffects {
	/** On-hit modifiers that apply a vanilla effect for the rolled number of seconds. */
	private static final Map<String, Holder<MobEffect>> HIT_EFFECTS = Map.of(
			"venomous", MobEffects.POISON,
			"withering", MobEffects.WITHER,
			"crippling", MobEffects.SLOWNESS,
			"weakening", MobEffects.WEAKNESS);
	/** Game time of each entity's last Freezing hit, for the cooldown. */
	private static final Map<LivingEntity, Long> LAST_FROZEN = new WeakHashMap<>();

	private ItemEffects() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (blocked || damageTaken <= 0 || !(source.getEntity() instanceof LivingEntity attacker)) {
				return;
			}
			ItemStack weapon = source.getWeaponItem();
			if (weapon == null) {
				return;
			}
			double vampiric = value(weapon, "vampiric");
			if (vampiric > 0) {
				attacker.heal((float) (damageTaken * vampiric));
			}
			for (var effect : HIT_EFFECTS.entrySet()) {
				double seconds = value(weapon, effect.getKey());
				if (seconds > 0) {
					victim.addEffect(new MobEffectInstance(effect.getValue(), (int) Math.round(seconds * 20)), attacker);
				}
			}
			double freezing = value(weapon, "freezing");
			if (freezing > 0 && victim.getRandom().nextDouble() < freezing) {
				freezingHit(victim);
			}
		});
	}

	/** The rolled value of a modifier on a working item, or 0 when the item lacks it or is Broken. */
	public static double value(ItemStack stack, String modifier) {
		if (stack.isEmpty() || stack.isBroken()) {
			return 0;
		}
		return ItemData.get(stack).flatMap(data -> data.modifiers().stream().filter(roll -> roll.id().equals(modifier)).findFirst())
				.map(ModifierRoll::value).orElse(0.0);
	}

	/** Applies the Freezing effect from a hit, unless the victim was frozen by a hit within the cooldown. */
	public static void freezingHit(LivingEntity victim) {
		var config = PrimordialConfig.get().temperature();
		long now = victim.level().getGameTime();
		Long last = LAST_FROZEN.get(victim);
		if (last != null && now - last < config.freezingHitCooldown() * 20L) {
			return;
		}
		LAST_FROZEN.put(victim, now);
		victim.addEffect(new MobEffectInstance(MobEffects.FREEZING, BodyTemperature.freezingHit(victim, config.freezingHitSeconds() * 20)));
	}
}
