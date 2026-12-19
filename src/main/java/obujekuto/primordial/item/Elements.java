package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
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
import obujekuto.primordial.mob.CombatConfig;
import obujekuto.primordial.mob.MobModifiers;

/**
 * Damage types beyond the physical hit. A weapon's element enchantments (Fire Aspect or Flame, Venomous, Withering,
 * Frostbitten) and a mob's element modifiers (Fiery, Venomous, Withering, Frostbitten) follow each hit with a hit of that
 * element, a share of the physical one; only the strongest counts in full. Physical Protection (vanilla Protection)
 * doesn't count against elements. Armor Protections (Fire Protection, vanilla's and Primordial's, Poison, Wither and Frost
 * Protection) and mob resistance modifiers cut that element's damage and shorten its effect. Poison never kills;
 * frost hits lightly but slows.
 */
public final class Elements {
	public enum Element {
		FIRE("fiery", "fireproof", "fire_protection", 1, ParticleTypes.FLAME),
		POISON("venomous", "poisonproof", "poison_protection", 1, ParticleTypes.ITEM_SLIME),
		WITHER("withering", "witherproof", "wither_protection", 1, ParticleTypes.SQUID_INK),
		FROST("frostbitten", "frostproof", "frost_protection", 0.5, ParticleTypes.SNOWFLAKE);

		/** The mob modifier and weapon enchantment that deal it (fire on weapons is Fire Aspect or Flame). */
		final String source;
		final String mobResistance;
		final String protection;
		/** Share of a full element hit this element deals. */
		final double strength;
		final SimpleParticleType particle;
		final ResourceKey<DamageType> damageType;

		Element(String source, String mobResistance, String protection, double strength, SimpleParticleType particle) {
			this.source = source;
			this.mobResistance = mobResistance;
			this.protection = protection;
			this.strength = strength;
			this.particle = particle;
			this.damageType = ResourceKey.create(Registries.DAMAGE_TYPE, Primordial.id(name().toLowerCase(java.util.Locale.ROOT)));
		}
	}

	/** Damage types of element hits. */
	public static final TagKey<DamageType> ELEMENT = TagKey.create(Registries.DAMAGE_TYPE, Primordial.id("element"));
	/** Fire Protection counts like the sheet's other Protections at rank X: 2% resistance per rank. */
	private static final double FIRE_PROTECTION_PER_RANK = 0.02;
	/** Worn armor, and a wolf's armor in the body slot. */
	private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY};

	private Elements() {
	}

	/** Freezing slows attacks as well as movement; a physical hit brings its element hits along. */
	public static void register() {
		MobEffects.FREEZING.value().addAttributeModifier(Attributes.ATTACK_SPEED, Primordial.id("frost"),
				-PrimordialConfig.get().combat().frostAttackSpeed(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (!blocked && damageTaken > 0 && victim.isAlive() && victim.level() instanceof ServerLevel level) {
				dealElements(level, victim, source, baseDamage);
			}
		});
	}

	/**
	 * Each element of the attacker deals its own hit, a share of the physical one, under its own damage type with its
	 * particles. Element hits skip armor and cooldown; resistances apply in {@link #resisted}.
	 */
	static void dealElements(ServerLevel level, LivingEntity victim, DamageSource source, float physical) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || source.is(DamageTypes.THORNS) || source.is(ELEMENT) || obujekuto.primordial.mob.MobAbilities.abilityHit()
				|| !(source.getDirectEntity() == attacker || source.getDirectEntity() instanceof Projectile)) {
			return;
		}
		CombatConfig config = PrimordialConfig.get().combat();
		Map<Element, Double> shares = new EnumMap<>(Element.class);
		Map<Element, Double> mobOrder = new java.util.LinkedHashMap<>();
		if (attacker instanceof Mob mob && mob.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB) != null) {
			// a mob's main element is its first; equal shares keep that order through the sort below
			for (var roll : mob.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB).modifiers()) {
				for (Element element : Element.values()) {
					if (element.source.equals(roll.id())) {
						mobOrder.put(element, roll.value() * config.mobElementMult());
					}
				}
			}
		} else if (source.getWeaponItem() != null) {
			for (Element element : Element.values()) {
				double share = element == Element.FIRE ? rank(source.getWeaponItem(), element) * config.elementDamagePerRank()
						: ItemEffects.value(source.getWeaponItem(), element.source);
				if (share > 0) {
					shares.put(element, share);
				}
			}
		}
		// a mob's main element is its first roll; a weapon's is its strongest
		List<Map.Entry<Element, Double>> strongestFirst = new ArrayList<>(mobOrder.isEmpty() ? shares.entrySet() : mobOrder.entrySet());
		if (mobOrder.isEmpty()) {
			strongestFirst.sort(Map.Entry.<Element, Double>comparingByValue(Comparator.reverseOrder()));
		}
		for (int i = 0; i < strongestFirst.size() && victim.isAlive(); i++) {
			Element element = strongestFirst.get(i).getKey();
			double share = strongestFirst.get(i).getValue() * (i == 0 ? 1 : config.secondaryElementShare());
			float damage = (float) (physical * share * element.strength);
			DamageSource hit = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(element.damageType),
					source.getDirectEntity(), attacker);
			if (victim.hurtServer(level, hit, damage)) {
				// the effect lasts 2 s plus 4 s per 100% damage
				int ticks = (int) Math.round((2 + 4 * share) * 20);
				switch (element) {
					case FIRE -> {
						if (attacker instanceof Mob) {
							victim.igniteForTicks(Math.max(victim.getRemainingFireTicks(), ticks));
						}
					}
					case POISON -> victim.addEffect(new MobEffectInstance(MobEffects.POISON, ticks), attacker);
					case WITHER -> victim.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks), attacker);
					case FROST -> {
						ItemEffects.freezingHit(victim);
						if (attacker instanceof Mob) {
							obujekuto.primordial.advancement.Advancements.freezingHit(victim);
						}
					}
				}
				level.sendParticles(element.particle, victim.getX(), victim.getY(0.5), victim.getZ(), 6 + (int) (6 * share),
						victim.getBbWidth() / 2, victim.getBbHeight() / 3, victim.getBbWidth() / 2, 0.02);
			}
		}
	}

	/**
	 * Element hits and burning, wither, freeze and poison damage over time, cut by the victim's resistance. Poison hits
	 * take a target down to 1 health, never further.
	 */
	public static float resisted(float amount, LivingEntity victim, DamageSource source) {
		Element element = source.is(DamageTypeTags.IS_FIRE) ? Element.FIRE
				: source.is(DamageTypes.WITHER) || source.is(Element.WITHER.damageType) ? Element.WITHER
				: source.is(DamageTypeTags.IS_FREEZING) ? Element.FROST
				: source.is(Element.POISON.damageType)
						|| source.is(DamageTypes.MAGIC) && source.getEntity() == null && victim.hasEffect(MobEffects.POISON) ? Element.POISON
				: null;
		if (element == null) {
			return amount;
		}
		// players' Fire Protection already counts against fire in vanilla
		float resisted = element == Element.FIRE && victim instanceof Player ? amount : (float) (amount * (1 - resistance(victim, element)));
		return source.is(Element.POISON.damageType) ? Math.max(0, Math.min(resisted, victim.getHealth() - 1)) : resisted;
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
		// a mob resists the elements it deals itself by half
		double resistance = MobModifiers.value(victim, element.mobResistance) + (MobModifiers.value(victim, element.source) > 0 ? 0.5 : 0);
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack piece = victim.getItemBySlot(slot);
			resistance += ItemEffects.value(piece, element.protection) + (element == Element.FIRE
					? piece.getEnchantments().getLevel(victim.registryAccess().getOrThrow(Enchantments.FIRE_PROTECTION)) * FIRE_PROTECTION_PER_RANK : 0);
		}
		return Math.min(resistance, PrimordialConfig.get().combat().resistanceCap());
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
