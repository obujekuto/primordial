package obujekuto.primordial.core.data;

import net.minecraft.world.entity.LivingEntity;

/** Every living entity remembers its health and absorption as its last hit began (see LivingEntityMixin). */
public interface HealthBeforeHit {
	float primordial$healthBeforeHit();

	/** Damage a hit really did: never more than the health and absorption the victim had left. */
	static float dealt(LivingEntity victim, float damageTaken) {
		return Math.min(damageTaken, ((HealthBeforeHit) victim).primordial$healthBeforeHit());
	}

	/** Health and absorption the hit took, after armor and everything else. */
	static float lost(LivingEntity victim) {
		return ((HealthBeforeHit) victim).primordial$healthBeforeHit() - victim.getHealth() - victim.getAbsorptionAmount();
	}
}
