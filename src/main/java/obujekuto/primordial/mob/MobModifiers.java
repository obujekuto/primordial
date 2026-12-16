package obujekuto.primordial.mob;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Mob rarity and modifiers, rolled at spawn from the mob's level: attribute modifiers, on-hit effects, and the
 * defensive ones that tick (Regenerating, Shielded). Behaviours are in {@link MobBehaviours}.
 */
public final class MobModifiers {
	private record Stat(Holder<Attribute> attribute, AttributeModifier.Operation operation, double factor) {
	}

	/** Modifiers that are plain attribute changes. Hulking also grows the mob by half its health bonus. */
	private static final Map<String, List<Stat>> ATTRIBUTES = Map.of(
			"armored", List.of(new Stat(Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, 1)),
			"hulking", List.of(new Stat(Attributes.MAX_HEALTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1),
					new Stat(Attributes.SCALE, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.5)),
			"unstoppable", List.of(new Stat(Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE, 1)),
			"hasted", List.of(new Stat(Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1),
					new Stat(Attributes.FLYING_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1)),
			"leaping", List.of(new Stat(Attributes.JUMP_STRENGTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1)),
			"shielded", List.of(new Stat(Attributes.MAX_ABSORPTION, AttributeModifier.Operation.ADD_VALUE, 1)));

	/** On-hit modifiers that apply a vanilla effect for their rolled number of seconds. */
	private static final Map<String, Holder<MobEffect>> HIT_EFFECTS = Map.of(
			"blinding", MobEffects.BLINDNESS,
			"venomous", MobEffects.POISON,
			"weakening", MobEffects.WEAKNESS,
			"withering", MobEffects.WITHER);

	/** Shielded absorption comes back after this long without being hurt. */
	private static final int SHIELD_REFRESH_TICKS = 200;

	private MobModifiers() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (blocked || damageTaken <= 0 || source.is(obujekuto.primordial.item.Elements.ELEMENT)) {
				return;
			}
			if (source.getEntity() instanceof Mob attacker) {
				onHit(attacker, victim, damageTaken);
			}
			double thorned = value(victim, "thorned");
			if (thorned > 0 && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
					&& !source.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS) && victim.level() instanceof ServerLevel level) {
				attacker.hurtServer(level, level.damageSources().thorns(victim), (float) (damageTaken * thorned));
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(source.is(DamageTypeTags.IS_FIRE) && value(entity, "fiery") > 0));
	}

	/** Rarity by level, then that many modifiers from the pool allowed for the mob's type. Harmless mobs get none. */
	public static MobData roll(Mob mob, int level) {
		if (mob.typeHolder().is(MobLevels.HEALTH_ONLY)) {
			return new MobData(level, Rarity.COMMON, List.of());
		}
		var config = PrimordialConfig.get();
		int maxLevel = config.player().maxLevel();
		Rarity rarity = config.rarity().rarity(level, maxLevel, mob.getRandom().nextDouble());
		return roll(mob, level, rarity);
	}

	/** Modifiers for a given rarity; the stored rarity drops to match when the mob allows fewer modifiers. */
	public static MobData roll(Mob mob, int level, Rarity rarity) {
		var config = PrimordialConfig.get();
		String type = EntityType.getKey(mob.getType()).getPath();
		List<ModifierRoll> rolls = ModifierRolls.roll(config.mobModifiers().values(), type, rarity, level,
				config.player().maxLevel(), ThreadLocalRandom.current());
		return new MobData(level, Rarity.forCount(rolls.size()), rolls);
	}

	/** Sets the modifiers' attributes (replacing earlier ones) and fills Shielded absorption. */
	public static void apply(Mob mob, MobData data) {
		for (var entry : ATTRIBUTES.entrySet()) {
			for (Stat stat : entry.getValue()) {
				AttributeInstance instance = mob.getAttribute(stat.attribute());
				if (instance != null) {
					instance.removeModifier(Primordial.id("mob." + entry.getKey()));
				}
			}
		}
		for (ModifierRoll roll : data.modifiers()) {
			for (Stat stat : ATTRIBUTES.getOrDefault(roll.id(), List.of())) {
				AttributeInstance instance = mob.getAttribute(stat.attribute());
				if (instance != null) {
					instance.addPermanentModifier(new AttributeModifier(Primordial.id("mob." + roll.id()), roll.value() * stat.factor(), stat.operation()));
				}
			}
		}
		mob.setAbsorptionAmount((float) value(mob, "shielded"));
		MobBehaviours.apply(mob, data);
	}

	/** "Level 40 Zombie (Hasted, Vampiric)": rarity color, modifier list in gray. */
	public static MutableComponent nameplate(Mob mob, MobData data) {
		String petName = mob.getAttached(PrimordialData.PET_NAME);
		Component type = petName != null ? Component.literal(petName) : mob.getType().getDescription();
		MutableComponent name = Component.literal("Level " + data.level() + " ").append(type).withStyle(data.rarity().color());
		if (data.modifiers().isEmpty()) {
			return name;
		}
		Map<String, ModifierDefinition> pool = PrimordialConfig.get().mobModifiers();
		String list = data.modifiers().stream().map(roll -> pool.containsKey(roll.id()) ? pool.get(roll.id()).name() : roll.id())
				.collect(Collectors.joining(", ", " (", ")"));
		return name.append(Component.literal(list).withStyle(ChatFormatting.GRAY));
	}

	/** The rolled value of a modifier on the entity, or 0. */
	public static double value(LivingEntity entity, String modifier) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		if (data == null) {
			return 0;
		}
		for (ModifierRoll roll : data.modifiers()) {
			if (roll.id().equals(modifier)) {
				return roll.value();
			}
		}
		return 0;
	}

	/** Whether the entity has the modifier, for ones without a value such as Sunproof. */
	public static boolean has(LivingEntity entity, String modifier) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		return data != null && data.modifiers().stream().anyMatch(roll -> roll.id().equals(modifier));
	}

	/** Brutal: more damage from every hit the mob deals. Sharpshooter: more from its projectiles. */
	public static float scaleDamage(float amount, DamageSource source) {
		if (!(source.getEntity() instanceof Mob attacker)) {
			return amount;
		}
		double sharpshooter = source.getDirectEntity() instanceof Projectile ? value(attacker, "sharpshooter") : 0;
		return (float) (amount * (1 + value(attacker, "brutal")) * (1 + sharpshooter));
	}

	/** Once a second: Regenerating heals, Shielded refills out of combat, then the behaviours. */
	public static void tick(Mob mob) {
		double regenerating = value(mob, "regenerating");
		if (regenerating > 0) {
			mob.heal((float) regenerating);
		}
		double shielded = value(mob, "shielded");
		if (shielded > 0 && mob.getAbsorptionAmount() < shielded && mob.tickCount - mob.getLastHurtByMobTimestamp() > SHIELD_REFRESH_TICKS) {
			mob.setAbsorptionAmount((float) shielded);
		}
		MobBehaviours.tick(mob);
	}

	private static void onHit(Mob attacker, LivingEntity victim, float damage) {
		MobData data = attacker.getAttached(PrimordialData.MOB);
		if (data == null) {
			return;
		}
		for (ModifierRoll roll : data.modifiers()) {
			Holder<MobEffect> effect = HIT_EFFECTS.get(roll.id());
			if (effect != null) {
				victim.addEffect(new MobEffectInstance(effect, (int) Math.round(roll.value() * 20)), attacker);
			}
			switch (roll.id()) {
				case "fiery" -> victim.igniteForSeconds((float) roll.value());
				case "freezing" -> {
					if (victim.getRandom().nextDouble() < roll.value()) {
						ItemEffects.freezingHit(victim);
						obujekuto.primordial.advancement.Advancements.freezingHit(victim);
					}
				}
				case "vampiric" -> attacker.heal((float) (damage * roll.value()));
				default -> {
				}
			}
		}
	}
}
