package obujekuto.primordial.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.jspecify.annotations.Nullable;

/** Primordial's armor formula, in place of vanilla's. */
public final class Defense {
	private Defense() {
	}

	/**
	 * What is left of a hit after armor. Armor points and the protections against this kind of damage add up to defense
	 * d, which blocks d / (d + armor_half). Toughness t then takes t / (t + toughness_half) off the part above
	 * toughness_from of the victim's max health.
	 */
	public static float absorb(LivingEntity victim, float damage, DamageSource source) {
		var combat = PrimordialConfig.get().combat();
		double armor = victim.getAttributeValue(Attributes.ARMOR);
		ItemStack weapon = source.getWeaponItem();
		if (weapon != null && victim.level() instanceof ServerLevel level) {
			// Breach takes its share off the armor points
			armor *= Math.clamp(EnchantmentHelper.modifyArmorEffectiveness(level, weapon, victim, source, 1), 0, 1);
		}
		String protection = protection(source);
		double defense = armor + (protection == null ? 0 : ItemEffects.worn(victim, protection));
		double left = damage * combat.armorHalf() / (combat.armorHalf() + defense);
		double big = victim.getMaxHealth() * combat.toughnessFrom();
		if (left > big) {
			left = big + (left - big) * combat.toughnessHalf() / (combat.toughnessHalf() + victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		}
		return (float) left;
	}

	/** The protection that adds armor against this damage, if one does. */
	static @Nullable String protection(DamageSource source) {
		return source.is(ItemEffects.MELEE) ? "melee_protection" : source.is(DamageTypeTags.IS_PROJECTILE) ? "projectile_protection"
				: source.is(DamageTypeTags.IS_EXPLOSION) ? "blast_protection" : null;
	}
}
