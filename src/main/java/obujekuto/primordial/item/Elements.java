package obujekuto.primordial.item;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.HealthBeforeHit;
import obujekuto.primordial.mixin.item.LivingEntityAccessor;
import obujekuto.primordial.mob.CombatConfig;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.temperature.TemperatureState;

/**
 * Damage over time that follows a hit. A weapon's element enchantments (Fire Aspect or Flame, Venomous, Withering,
 * Frostbitten) and a mob's element modifiers (Fiery, Venomous, Withering, Frostbitten) start an effect whose total is a
 * share of what the hit did after armor. Every hit runs its own timer, and an element's hits tick together once a second
 * under its own damage type, through armor and the hurt cooldown. A weapon has one element; a mob's second one counts for
 * less. Vanilla's effect (flames, Poison, Wither, Freezing) shows it, without its own damage.
 * Extras grow with the rank: poison weakens healing and never kills, fire spreads between monsters, frost slows.
 * Fire, Poison, Wither and Frost Protection and mob resistance modifiers cut the damage and the extras; the mob modifiers
 * also keep the effect itself off. Hardened is their counterpart for physical hits.
 */
public final class Elements {
	public enum Element {
		FIRE("fiery", "fireproof", "fire_protection", ParticleTypes.FLAME),
		POISON("venomous", "poisonproof", "poison_protection", ParticleTypes.ITEM_SLIME),
		WITHER("withering", "witherproof", "wither_protection", ParticleTypes.SQUID_INK),
		FROST("frostbitten", "frostproof", "frost_protection", ParticleTypes.SNOWFLAKE);

		/** The mob modifier and weapon enchantment that deal it (fire on weapons is Fire Aspect or Flame). */
		final String source;
		final String mobResistance;
		final String protection;
		final SimpleParticleType particle;
		final ResourceKey<DamageType> damageType;

		Element(String source, String mobResistance, String protection, SimpleParticleType particle) {
			this.source = source;
			this.mobResistance = mobResistance;
			this.protection = protection;
			this.particle = particle;
			this.damageType = ResourceKey.create(Registries.DAMAGE_TYPE, Primordial.id(name().toLowerCase(java.util.Locale.ROOT)));
		}
	}

	/** Damage types of the elements' ticks. */
	public static final TagKey<DamageType> ELEMENT = TagKey.create(Registries.DAMAGE_TYPE, Primordial.id("element"));
	/** Melee hits, arrows, tridents and other thrown things: what Hardened cuts. */
	private static final TagKey<DamageType> PHYSICAL = TagKey.create(Registries.DAMAGE_TYPE, Primordial.id("physical"));

	private static final int TICK = 20;
	/** How far apart two mobs' boxes may be to count as touching. */
	private static final double TOUCH = 0.3;
	private static final Identifier SLOW = Primordial.id("frost_slow");
	private static final Map<LivingEntity, Map<Element, Active>> ACTIVE = new WeakHashMap<>();
	/** True while an element puts its effect on a target, which already has the right length. */
	private static boolean applying;

	/** One hit's share: damage per tick, ticks left, who dealt it, and how strong its extras are, 1 at rank X. */
	private static final class Hit {
		final double perTick;
		final LivingEntity attacker;
		final double strength;
		int left;

		Hit(double perTick, int left, LivingEntity attacker, double strength) {
			this.perTick = perTick;
			this.left = left;
			this.attacker = attacker;
			this.strength = strength;
		}
	}

	/** An element at work on one target. */
	private static final class Active {
		final List<Hit> hits = new ArrayList<>();
		int age;
		double pending;
		/** The target shows the vanilla effect, so losing it (water, milk) ends the element. */
		boolean shown;
		/** More mobs this fire can light. */
		int spread;
	}

	private Elements() {
	}

	/** Freezing slows attacks as well as movement; a physical hit starts its elements. */
	public static void register() {
		MobEffects.FREEZING.value().addAttributeModifier(Attributes.ATTACK_SPEED, Primordial.id("frost"),
				-PrimordialConfig.get().combat().frostAttackSpeed(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		// powder snow freezes without the Freezing effect
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> !(source.is(DamageTypes.FREEZE) && (keepsOff(victim, Element.FROST) || replacesFreezing(victim))
				|| source.is(DamageTypes.ON_FIRE) && active(victim, Element.FIRE)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (!blocked && damageTaken > 0 && victim.isAlive() && victim.level() instanceof ServerLevel level) {
				start(level, victim, source, HealthBeforeHit.lost(victim));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (LivingEntity victim : List.copyOf(ACTIVE.keySet())) {
				tick(victim);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
	}

	/** Each element of the attacker starts on the victim, for a share of what the hit did. */
	private static void start(ServerLevel level, LivingEntity victim, DamageSource source, float dealt) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || source.is(DamageTypes.THORNS) || source.is(ELEMENT) || obujekuto.primordial.mob.MobAbilities.abilityHit(source)
				|| !(source.getDirectEntity() == attacker || source.getDirectEntity() instanceof Projectile)) {
			return;
		}
		PrimordialConfig all = PrimordialConfig.get();
		CombatConfig config = all.combat();
		Map<Element, Double> shares = new LinkedHashMap<>();
		if (attacker instanceof Mob mob && mob.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB) != null) {
			// a mob's main element is its first
			for (String id : mob.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB).modifiers()) {
				for (Element element : Element.values()) {
					if (element.source.equals(id)) {
						shares.put(element, MobModifiers.value(mob, id) * config.mobElementMult());
					}
				}
			}
		}
		Map<Element, Double> strengths = new HashMap<>();
		if (source.getWeaponItem() != null) {
			for (Element element : Element.values()) {
				// of the elements on mobs' weapons only fire works, a wolf's armor has them all
				if (attacker instanceof Mob && element != Element.FIRE && !(attacker instanceof net.minecraft.world.entity.animal.wolf.Wolf)) {
					continue;
				}
				ItemStack weapon = source.getWeaponItem();
				double share = element == Element.FIRE ? Math.max(ItemEffects.value(weapon, "fire_aspect"), ItemEffects.value(weapon, "flame"))
						: ItemEffects.value(weapon, element.source);
				if (share > 0 && shares.putIfAbsent(element, share) == null) {
					strengths.put(element, (double) rank(weapon, element) / all.enchanting().maxRank());
				}
			}
		}
		double part = 1;
		for (var entry : shares.entrySet()) {
			Element element = entry.getKey();
			double share = entry.getValue() * part;
			double strength = strengths.getOrDefault(element, 1.0) * part;
			part = config.secondaryElementShare();
			if (resistance(victim, element) >= 1) {
				continue;
			}
			int ticks = Math.max(1, (int) Math.round(TICK * switch (element) {
				case FIRE -> config.fireSeconds();
				case POISON -> config.poisonSeconds();
				case WITHER -> config.witherSeconds();
				case FROST -> config.frostSeconds();
			}));
			if (element == Element.FROST) {
				ticks = ItemEffects.freezingHit(victim, ticks);
				if (attacker instanceof Mob) {
					obujekuto.primordial.advancement.Advancements.freezingHit(victim);
				}
				if (ticks <= 0) {
					continue;
				}
			}
			add(victim, element, new Hit(dealt * share / ticks, ticks, attacker, strength), element == Element.FIRE ? config.fireSpread() : 0);
			level.sendParticles(element.particle, victim.getX(), victim.getY(0.5), victim.getZ(), 6 + (int) (6 * share),
					victim.getBbWidth() / 2, victim.getBbHeight() / 3, victim.getBbWidth() / 2, 0.02);
		}
	}

	private static void add(LivingEntity victim, Element element, Hit hit, int spread) {
		Map<Element, Active> elements = ACTIVE.computeIfAbsent(victim, v -> new EnumMap<>(Element.class));
		Active active = elements.get(element);
		if (active == null) {
			active = new Active();
			active.spread = spread;
			elements.put(element, active);
		}
		if (element == Element.FIRE) {
			if (!keepsOff(victim, element)) {
				// two ticks longer than the damage, so the last of it still finds the target burning
				victim.setRemainingFireTicks(Math.max(victim.getRemainingFireTicks(), hit.left + 2));
			}
		} else {
			MobEffectInstance effect = new MobEffectInstance(effectOf(element), hit.left + 2);
			effect = ItemEffects.resilient(effect, victim);
			hit.left = Math.max(1, Math.min(hit.left, effect.getDuration()));
			applying = true;
			victim.addEffect(effect, hit.attacker);
			applying = false;
		}
		active.hits.add(hit);
		active.shown = shows(victim, element);
	}

	private static Holder<MobEffect> effectOf(Element element) {
		return element == Element.POISON ? MobEffects.POISON : element == Element.WITHER ? MobEffects.WITHER : MobEffects.FREEZING;
	}

	private static boolean shows(LivingEntity victim, Element element) {
		return element == Element.FIRE ? victim.getRemainingFireTicks() > 0 : victim.hasEffect(effectOf(element));
	}

	private static void tick(LivingEntity victim) {
		Map<Element, Active> elements = ACTIVE.get(victim);
		if (!victim.isAlive() || victim.isRemoved() || !(victim.level() instanceof ServerLevel level)) {
			ACTIVE.remove(victim);
			return;
		}
		for (Element element : List.copyOf(elements.keySet())) {
			Active active = elements.get(element);
			if (active.shown && !shows(victim, element)) {
				elements.remove(element);
				continue;
			}
			active.age++;
			LivingEntity attacker = active.hits.getLast().attacker;
			for (Hit hit : active.hits) {
				active.pending += hit.perTick;
				hit.left--;
			}
			active.hits.removeIf(hit -> hit.left <= 0);
			if (element == Element.FIRE && active.spread > 0 && active.age % 5 == 1 && !active.hits.isEmpty()) {
				spread(level, victim, active);
			}
			if (active.hits.isEmpty()) {
				if (element == Element.FROST && replacesFreezing(victim)) {
					// not fully frozen any more, or vanilla's freezing would add a last hit
					victim.setTicksFrozen(Math.min(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() - 10));
				}
				elements.remove(element);
			}
			if (active.age % TICK == 0 || active.hits.isEmpty()) {
				hurt(level, victim, element, (float) active.pending, attacker);
				active.pending = 0;
				if (!victim.isAlive()) {
					break;
				}
			}
		}
		slow(victim, victim.isAlive() ? strength(victim, Element.FROST) * PrimordialConfig.get().combat().frostSpeed() : 0);
		if (elements.isEmpty() || !victim.isAlive()) {
			ACTIVE.remove(victim);
		}
	}

	/** One tick of damage. The hurt cooldown stays as it was, so neither the tick nor the next real hit is lost. */
	private static void hurt(ServerLevel level, LivingEntity victim, Element element, float amount, LivingEntity attacker) {
		if (element == Element.POISON && victim.getHealth() <= 1) {
			return;
		}
		LivingEntityAccessor cooldown = (LivingEntityAccessor) victim;
		int time = victim.damageCooldownTime;
		float last = cooldown.primordial$lastHurt();
		victim.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(element.damageType), attacker), amount);
		victim.damageCooldownTime = time;
		cooldown.primordial$setLastHurt(last);
	}

	/** A burning mob lights the monsters it touches, each with what is left of its own fire. Theirs doesn't spread. */
	private static void spread(ServerLevel level, LivingEntity victim, Active active) {
		if (!(victim instanceof Mob)) {
			return;
		}
		for (Mob other : level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(TOUCH),
				other -> other != victim && other instanceof Enemy && other.isAlive() && !active(other, Element.FIRE) && resistance(other, Element.FIRE) < 1)) {
			for (Hit hit : active.hits) {
				if (hit.attacker != other) {
					add(other, Element.FIRE, new Hit(hit.perTick, hit.left, hit.attacker, hit.strength), 0);
				}
			}
			if (active(other, Element.FIRE) && --active.spread == 0) {
				return;
			}
		}
	}

	public static boolean active(LivingEntity victim, Element element) {
		Map<Element, Active> elements = ACTIVE.get(victim);
		return elements != null && elements.containsKey(element);
	}

	/** How strong the element's extra is on the target: the strongest hit's, 1 at rank X, less what the target resists. */
	private static double strength(LivingEntity victim, Element element) {
		if (!active(victim, element)) {
			return 0;
		}
		return ACTIVE.get(victim).get(element).hits.stream().mapToDouble(hit -> hit.strength).max().orElse(0) * (1 - resistance(victim, element));
	}

	private static void slow(LivingEntity victim, double share) {
		AttributeInstance speed = victim.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		if (share > 0) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, -share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else {
			speed.removeModifier(SLOW);
		}
	}

	/** Poison: the target heals less, from anything. */
	public static float healing(float amount, LivingEntity target) {
		return (float) (amount * (1 - strength(target, Element.POISON) * PrimordialConfig.get().combat().poisonHealing()));
	}

	/** Mobs have no attack speed, so Frost makes them skip this share of their goals' ticks, attack cooldowns among them. */
	public static boolean skipsGoals(Mob mob) {
		double share = strength(mob, Element.FROST) * PrimordialConfig.get().combat().frostAttackSpeed();
		return share > 0 && mob.getRandom().nextDouble() < share;
	}

	/** Whether Frost's own damage and slowness stand in for vanilla's, which powder snow and a Freezing body keep. */
	public static boolean replacesFreezing(LivingEntity victim) {
		return active(victim, Element.FROST) && !victim.isInPowderSnow
				&& !(victim instanceof ServerPlayer player && BodyTemperature.affects(player) && BodyTemperature.state(player) == TemperatureState.FREEZING);
	}

	/**
	 * Element ticks and burning, wither, freeze and poison damage of other causes, cut by the victim's resistance. Poison
	 * takes a target down to 1 health, never further.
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
		float resisted = (float) (amount * (1 - resistance(victim, element)));
		return source.is(Element.POISON.damageType) ? Math.max(0, Math.min(resisted, victim.getHealth() - 1)) : resisted;
	}

	/** Whether the mob's resistance modifier, at any rank, keeps the element's burning, Poison, Wither or Freezing off it. */
	public static boolean keepsOff(LivingEntity target, Element element) {
		return MobModifiers.has(target, element.mobResistance);
	}

	/** The element whose effect this is, or null. */
	public static Element elementOf(Holder<MobEffect> type) {
		return type.is(MobEffects.POISON) ? Element.POISON : type.is(MobEffects.WITHER) ? Element.WITHER
				: type.is(MobEffects.FREEZING) ? Element.FROST : null;
	}

	/** Hardened: less damage from physical hits. Applied with armor, so the element that follows is smaller too. */
	public static float hardened(float amount, LivingEntity victim, DamageSource source) {
		return source.is(PHYSICAL) ? (float) (amount * (1 - MobModifiers.value(victim, "hardened"))) : amount;
	}

	/** Harmful effects last shorter with Resilient, and Poison, Wither and Freezing on resistant targets. An element's own already has its length. */
	public static MobEffectInstance shortenEffect(MobEffectInstance given, LivingEntity target) {
		if (applying) {
			return given;
		}
		MobEffectInstance effect = ItemEffects.resilient(given, target);
		Holder<MobEffect> type = effect.getEffect();
		Element element = elementOf(type);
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
		resistance += ItemEffects.worn(victim, element.protection);
		return Math.min(resistance, PrimordialConfig.get().combat().resistanceCap());
	}

	/** The weapon's rank in an element: Fire Aspect or Flame for fire, the element's own enchantment otherwise. */
	public static int rank(ItemStack weapon, Element element) {
		if (element == Element.FIRE) {
			var enchantments = weapon.getEnchantments();
			int best = 0;
			for (var entry : enchantments.entrySet()) {
				if (entry.getKey().is(VanillaRanks.FIRE_ASPECT) || entry.getKey().is(VanillaRanks.FLAME)) {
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
