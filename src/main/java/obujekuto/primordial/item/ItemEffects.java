package obujekuto.primordial.item;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.rarity.ModifierRoll;

/** The item modifiers that need code: on-hit effects, projectile damage, durability and draw speed. */
public final class ItemEffects {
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
			double fiery = value(weapon, "fiery");
			if (fiery > 0) {
				victim.igniteForSeconds((float) fiery);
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

	/** Powerful: more damage from projectiles fired by the item. */
	public static float scaleDamage(float amount, DamageSource source) {
		if (!(source.getDirectEntity() instanceof Projectile)) {
			return amount;
		}
		ItemStack weapon = source.getWeaponItem();
		return weapon == null ? amount : (float) (amount * (1 + value(weapon, "powerful")));
	}

	/** Durable: each point of durability loss has a chance to be ignored. */
	public static int durabilityLoss(ItemStack stack, int loss, RandomSource random) {
		double chance = value(stack, "durable");
		if (chance <= 0) {
			return loss;
		}
		int kept = 0;
		for (int i = 0; i < loss; i++) {
			if (random.nextDouble() >= chance) {
				kept++;
			}
		}
		return kept;
	}
}
