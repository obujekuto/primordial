package obujekuto.primordial.mob;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ConversionType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.mixin.mob.MobAccessor;
import obujekuto.primordial.rarity.Rarity;

/**
 * Rolls a rarity and modifiers for every mob that can hurt a player the first time it enters a world, stores them,
 * and makes Rare and stronger mobs tougher (max health through an attribute modifier, damage dealt through
 * {@link #scaleDamage}) and permanent: they never despawn. The Ender Dragon, Wither and Warden have their own health. Area fatigue lowers the chance of Rare and stronger.
 * Mobs from spawners, spawn eggs, breeding and commands stay Common.
 */
public final class MobRarity {
	/** Non-hostile mobs that still roll a rarity. Hostile mobs ({@link Enemy}) always do. */
	public static final TagKey<EntityType<?>> ROLLS_RARITY = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("rolls_rarity"));
	/** Harmless neutral mobs: always Common, no modifiers. */
	public static final TagKey<EntityType<?>> HARMLESS = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("harmless"));

	private static final Identifier HEALTH_MODIFIER = Primordial.id("rarity_health");
	private static final Identifier MIN_HEALTH_MODIFIER = Primordial.id("rarity_min_health");
	/** Size of the biggest slimes and magma cubes that spawn naturally. */
	private static final int FULL_CUBE_SIZE = 4;

	private MobRarity() {
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && PrimordialConfig.get().systems().danger()) {
				setBossHealth(mob);
			}
			if (entity instanceof Mob mob && !mob.hasAttached(PrimordialData.MOB) && rolls(mob) && PrimordialConfig.get().systems().danger()) {
				assign(mob, Legendary.roll(mob, level).withSpawn(mob.blockPosition()));
				mob.setHealth(mob.getMaxHealth());
				ElementModels.match(mob, level);
			} else if (entity instanceof Mob mob && mob.hasAttached(PrimordialData.MOB) && mob.getAttached(PrimordialData.MOB).rarity() == Rarity.LEGENDARY) {
				Legendary.track(mob);
			}
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, params) -> {
			MobData data = previous.getAttached(PrimordialData.MOB);
			if (data == null) {
				return;
			}
			if (params.type() != ConversionType.SPLIT_ON_DEATH) {
				assign(converted, data);
				return;
			}
			// Pieces of a slime or magma cube are Common, without the nameplate and permanence vanilla copied over.
			if (previous.hasCustomName() && previous.getCustomName().equals(MobModifiers.nameplate(previous, data))) {
				converted.setCustomName(null);
				((MobAccessor) converted).primordial$setPersistenceRequired(false);
			}
			assign(converted, new MobData(Rarity.COMMON, List.of(), false, data.spawn(), Optional.empty()));
		});
	}

	/** The bosses' health from the config, however they appeared. A hurt boss keeps its share of health. */
	private static void setBossHealth(Mob mob) {
		DangerConfig config = PrimordialConfig.get().danger();
		double health;
		if (mob.getType() == EntityTypes.ENDER_DRAGON) {
			health = config.healthEnderDragon();
		} else if (mob.getType() == EntityTypes.WITHER) {
			health = config.healthWither();
		} else if (mob.getType() == EntityTypes.WARDEN) {
			health = config.healthWarden();
		} else {
			return;
		}
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		double old = maxHealth.getBaseValue();
		if (old != health) {
			maxHealth.setBaseValue(health);
			mob.setHealth((float) (mob.getHealth() * health / old));
		}
	}

	/** The share of its rarity's minimum health a mob gets: less for small slimes and none for pets. */
	private static double minHealthShare(Mob mob) {
		if (mob instanceof AbstractCubeMob cube) {
			return Math.min(1, Math.pow((double) cube.getSize() / FULL_CUBE_SIZE, 2));
		}
		return mob instanceof TamableAnimal pet && pet.isTame() ? 0 : 1;
	}

	public static boolean rolls(Mob mob) {
		return mob instanceof Enemy || mob.typeHolder().is(ROLLS_RARITY) || KillerBunny.is(mob);
	}

	/** Stores the data and applies its health and modifiers. Uncommon and stronger mobs get a nameplate; a Legendary gets its own name. Safe to call again on the same mob. */
	public static void assign(Mob mob, MobData data) {
		if (data.rarity() == Rarity.LEGENDARY && data.name().isEmpty()) {
			data = data.withName(Legendary.name(mob.getRandom()));
		}
		MobData old = mob.getAttached(PrimordialData.MOB);
		boolean ours = !mob.hasCustomName() || old != null && mob.getCustomName().equals(MobModifiers.nameplate(mob, old))
				|| KillerBunny.is(mob) && mob.getCustomName().equals(KillerBunny.NAME);
		mob.setAttached(PrimordialData.MOB, data);
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			DangerConfig config = PrimordialConfig.get().danger();
			double bonus = config.healthMult(data.rarity()) - 1;
			// Raises the health the multiplier and Hulking work on, so the minimum comes out before Hulking.
			double missing = config.healthMin(data.rarity()) * minHealthShare(mob) / (1 + bonus) - maxHealth.getBaseValue();
			if (missing > 0) {
				maxHealth.addOrReplacePermanentModifier(new AttributeModifier(MIN_HEALTH_MODIFIER, missing, AttributeModifier.Operation.ADD_VALUE));
			} else {
				maxHealth.removeModifier(MIN_HEALTH_MODIFIER);
			}
			if (bonus > 0) {
				maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MODIFIER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
			} else {
				maxHealth.removeModifier(HEALTH_MODIFIER);
			}
		}
		MobModifiers.apply(mob, data);
		if (data.rarity().compareTo(Rarity.RARE) >= 0) {
			mob.setPersistenceRequired();
		}
		if (ours) {
			mob.setCustomName(data.rarity() != Rarity.COMMON ? MobModifiers.nameplate(mob, data) : KillerBunny.is(mob) ? KillerBunny.NAME : null);
		}
		if (data.rarity() == Rarity.LEGENDARY) {
			Legendary.track(mob);
		}
	}

	/** Kill XP times the rarity's reward multiplier and area fatigue. Mobs without a rarity get only area fatigue. */
	public static int scaleExperience(int experience, LivingEntity entity) {
		if (experience == 0) {
			return 0;
		}
		double multiplier = KillRules.fatigueMultiplier(entity);
		MobData data = entity.getAttached(PrimordialData.MOB);
		if (data != null) {
			multiplier *= PrimordialConfig.get().rarity().rewardMult(data.rarity());
		}
		return (int) Math.round(experience * multiplier);
	}

	/** Damage of Rare and stronger attackers, for every kind of hit: melee, projectiles, explosions. */
	public static float scaleDamage(float amount, DamageSource source) {
		if (!(source.getEntity() instanceof Mob attacker)) {
			return amount;
		}
		MobData data = attacker.getAttached(PrimordialData.MOB);
		return data == null ? amount : (float) (amount * PrimordialConfig.get().danger().damageMult(data.rarity()));
	}
}
