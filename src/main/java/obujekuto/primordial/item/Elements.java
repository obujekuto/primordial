package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.level.LevelsConfig;
import obujekuto.primordial.mob.MobModifiers;

/**
 * Damage types beyond the physical hit. A weapon's element enchantments (Fire Aspect or Flame, Venomous, Withering,
 * Freezing) and a mob's element modifiers (Fiery, Venomous, Withering, Freezing) add a share of the hit as that
 * element; only the strongest counts in full. Armor Protections (vanilla Fire Protection, Poison, Wither and Frost
 * Protection) and mob resistance modifiers cut that element's damage and shorten its effect. Poison never kills;
 * frost hits lightly but slows.
 */
public final class Elements {
	public enum Element {
		FIRE("fiery", "fireproof", null, 1),
		POISON("venomous", "antivenom", "poison_protection", 1),
		WITHER("withering", "undying", "wither_protection", 1),
		FROST("freezing", "thawed", "frost_protection", 0.5);

		/** The mob modifier and weapon enchantment that deal it (fire on weapons is Fire Aspect or Flame). */
		final String source;
		final String mobResistance;
		final String protection;
		/** Share of a full element hit this element deals. */
		final double strength;

		Element(String source, String mobResistance, String protection, double strength) {
			this.source = source;
			this.mobResistance = mobResistance;
			this.protection = protection;
			this.strength = strength;
		}
	}

	/** Fire Protection counts like the sheet's other Protections at rank X: 2% resistance per rank. */
	private static final double FIRE_PROTECTION_PER_RANK = 0.02;
	private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private Elements() {
	}

	/** Freezing slows attacks as well as movement. */
	public static void register() {
		MobEffects.FREEZING.value().addAttributeModifier(Attributes.ATTACK_SPEED, Primordial.id("frost"),
				-PrimordialConfig.get().levels().frostAttackSpeed(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	/** The physical hit plus its element damage, after the victim's resistances. */
	public static float addElements(float physical, LivingEntity victim, DamageSource source) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || source.is(DamageTypes.THORNS)
				|| !(source.getDirectEntity() == attacker || source.getDirectEntity() instanceof Projectile)) {
			return physical;
		}
		LevelsConfig config = PrimordialConfig.get().levels();
		Map<Element, Double> shares = new EnumMap<>(Element.class);
		if (attacker instanceof Mob mob) {
			for (Element element : Element.values()) {
				if (MobModifiers.value(mob, element.source) > 0) {
					shares.put(element, config.mobElementDamage());
				}
			}
		} else if (source.getWeaponItem() != null) {
			ItemStack weapon = source.getWeaponItem();
			for (Element element : Element.values()) {
				int rank = rank(weapon, element);
				if (rank > 0) {
					shares.put(element, rank * config.elementDamagePerRank());
				}
			}
		}
		if (shares.isEmpty()) {
			return physical;
		}
		List<Map.Entry<Element, Double>> strongestFirst = new ArrayList<>(shares.entrySet());
		strongestFirst.sort(Map.Entry.<Element, Double>comparingByValue(Comparator.reverseOrder()));
		float total = physical;
		float poison = 0;
		for (int i = 0; i < strongestFirst.size(); i++) {
			Element element = strongestFirst.get(i).getKey();
			double share = strongestFirst.get(i).getValue() * (i == 0 ? 1 : config.secondaryElementShare());
			float damage = (float) (physical * share * element.strength * (1 - resistance(victim, element)));
			if (element == Element.POISON) {
				poison = damage;
			} else {
				total += damage;
			}
		}
		// poison takes a target down to 1 health, never further
		return total + Math.max(0, Math.min(poison, victim.getHealth() - 1 - total));
	}

	/** Burning, wither, freeze and poison damage over time, cut by the victim's resistance to it. */
	public static float damageOverTime(float amount, LivingEntity victim, DamageSource source) {
		Element element = source.is(DamageTypeTags.IS_FIRE) ? Element.FIRE
				: source.is(DamageTypes.WITHER) ? Element.WITHER
				: source.is(DamageTypes.FREEZE) ? Element.FROST
				: source.is(DamageTypes.MAGIC) && source.getEntity() == null && victim.hasEffect(MobEffects.POISON) ? Element.POISON
				: null;
		// players' Fire Protection already shortens and softens burning in vanilla
		if (element == null || element == Element.FIRE && victim instanceof Player) {
			return amount;
		}
		return (float) (amount * (1 - resistance(victim, element)));
	}

	/** Poison, Wither and Freezing last shorter on resistant targets. */
	public static MobEffectInstance shortenEffect(MobEffectInstance effect, LivingEntity target) {
		Holder<MobEffect> type = effect.getEffect();
		Element element = type.is(MobEffects.POISON) ? Element.POISON : type.is(MobEffects.WITHER) ? Element.WITHER
				: type.is(MobEffects.FREEZING) ? Element.FROST : null;
		if (element == null || effect.isInfiniteDuration()) {
			return effect;
		}
		double resistance = resistance(target, element);
		if (resistance <= 0) {
			return effect;
		}
		int duration = Math.max(1, (int) Math.round(effect.getDuration() * (1 - resistance)));
		return new MobEffectInstance(type, duration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
	}

	/** From 0 to the resistance cap; 1 for targets vanilla makes immune. */
	public static double resistance(LivingEntity victim, Element element) {
		boolean immune = switch (element) {
			case FIRE -> victim.fireImmune();
			case POISON -> !victim.canBeAffected(new MobEffectInstance(MobEffects.POISON));
			case WITHER -> !victim.canBeAffected(new MobEffectInstance(MobEffects.WITHER));
			case FROST -> !victim.canFreeze();
		};
		if (immune) {
			return 1;
		}
		double resistance = MobModifiers.value(victim, element.mobResistance);
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack piece = victim.getItemBySlot(slot);
			resistance += element == Element.FIRE
					? piece.getEnchantments().getLevel(victim.registryAccess().getOrThrow(Enchantments.FIRE_PROTECTION)) * FIRE_PROTECTION_PER_RANK
					: ItemEffects.value(piece, element.protection);
		}
		return Math.min(resistance, PrimordialConfig.get().levels().resistanceCap());
	}

	/** The weapon's rank in an element: Fire Aspect or Flame for fire, the element's own enchantment otherwise. */
	public static int rank(ItemStack weapon, Element element) {
		if (element == Element.FIRE) {
			var enchantments = weapon.getEnchantments();
			int best = 0;
			for (var entry : enchantments.entrySet()) {
				if (entry.getKey().is(Enchantments.FIRE_ASPECT) || entry.getKey().is(Enchantments.FLAME)) {
					best = Math.max(best, entry.getIntValue());
				}
			}
			return best;
		}
		for (var entry : weapon.getEnchantments().entrySet()) {
			if (entry.getKey().is(Primordial.id(element.source))) {
				return entry.getIntValue();
			}
		}
		return 0;
	}
}
