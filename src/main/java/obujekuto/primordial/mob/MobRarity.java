package obujekuto.primordial.mob;

import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.mixin.mob.MobAccessor;
import obujekuto.primordial.rarity.Rarity;

/**
 * Rolls a rarity and modifiers for every mob that can hurt a player the first time it enters a world, stores them,
 * makes Uncommon and stronger mobs tougher (max health through an attribute modifier, damage dealt through
 * {@link #scaleDamage}) and Rare and stronger ones permanent: they never despawn. The Ender Dragon, Wither and Warden are always Legendary. Area fatigue lowers the chance of Rare and stronger.
 * Mobs from spawners, spawn eggs, breeding and commands stay Common.
 */
public final class MobRarity {
	/** Non-hostile mobs that still roll a rarity. Hostile mobs ({@link Enemy}) always do. */
	public static final TagKey<EntityType<?>> ROLLS_RARITY = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("rolls_rarity"));
	/** Always Common, no modifiers. */
	public static final TagKey<EntityType<?>> ALWAYS_COMMON = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("always_common"));

	private static final Identifier HEALTH_MODIFIER = Primordial.id("rarity_health");
	private static final Identifier MIN_HEALTH_MODIFIER = Primordial.id("rarity_min_health");
	/** Size of the biggest slimes and magma cubes that spawn naturally. */
	private static final int FULL_CUBE_SIZE = 4;

	private MobRarity() {
	}

	/** Rare and stronger mobs never pick up gear (anything with durability), so a player's lost kit can't arm them. */
	public static boolean leavesGear(Mob mob, ItemStack stack) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		return data != null && data.rarity().compareTo(Rarity.RARE) >= 0 && stack.has(DataComponents.MAX_DAMAGE);
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			// the configured hit is with the axe they spawn with, which adds 8 (iron) or 6 (golden)
			if (PrimordialConfig.get().systems().danger() && entity instanceof Mob mob) {
				if (mob.getType() == EntityTypes.VINDICATOR) {
					mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(0, PrimordialConfig.get().danger().damageVindicator() - 8));
				} else if (mob.getType() == EntityTypes.PIGLIN_BRUTE) {
					mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.max(0, PrimordialConfig.get().danger().damagePiglinBrute() - 6));
				}
			}
			if (entity instanceof Mob mob && isBoss(mob) && PrimordialConfig.get().systems().danger()) {
				loadBoss(mob, level);
			} else if (entity instanceof Mob mob && !mob.hasAttached(PrimordialData.MOB) && rolls(mob) && PrimordialConfig.get().systems().danger()) {
				assign(mob, Legendary.roll(mob, level).withSpawn(mob.blockPosition()));
				mob.setHealth(mob.getMaxHealth());
				ElementModels.match(mob, level);
			} else if (entity instanceof Mob mob && mob.hasAttached(PrimordialData.MOB) && mob.getAttached(PrimordialData.MOB).rarity() != Rarity.COMMON) {
				if (mob.typeHolder().is(ALWAYS_COMMON)) {
					clear(mob);
				} else if (mob.getAttached(PrimordialData.MOB).rarity() == Rarity.LEGENDARY) {
					Legendary.track(mob);
				}
			}
			if (entity instanceof Mob mob) {
				MobBehaviours.apply(mob);
			}
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, params) -> {
			MobData data = previous.getAttached(PrimordialData.MOB);
			if (data == null) {
				return;
			}
			if (params.type() != ConversionType.SPLIT_ON_DEATH) {
				assign(converted, data);
				// full health, as vanilla conversions give
				converted.setHealth(converted.getMaxHealth());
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

	/** Makes a mob that got a rarity before its kind became always Common a plain one. A player's own name for it stays. */
	private static void clear(Mob mob) {
		// nameplates are colored, name tags aren't
		if (mob.hasCustomName() && mob.getCustomName().getStyle().getColor() != null) {
			mob.setCustomName(null);
			((MobAccessor) mob).primordial$setPersistenceRequired(false);
		}
		assign(mob, MobData.COMMON);
	}

	/** The Ender Dragon, Wither and Warden: always Legendary, with their own name, health and damage. */
	public static boolean isBoss(Mob mob) {
		return mob.getType() == EntityTypes.ENDER_DRAGON || mob.getType() == EntityTypes.WITHER || mob.getType() == EntityTypes.WARDEN;
	}

	/** Gives a boss the config's health and, the first time, a Legendary's modifiers, however it appeared. A hurt boss keeps its share of health. */
	private static void loadBoss(Mob mob, ServerLevel level) {
		DangerConfig config = PrimordialConfig.get().danger();
		double health;
		if (mob.getType() == EntityTypes.ENDER_DRAGON) {
			health = config.healthEnderDragon();
		} else if (mob.getType() == EntityTypes.WITHER) {
			health = config.healthWither();
		} else {
			health = config.healthWarden();
		}
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		double old = maxHealth.getBaseValue();
		if (old != health) {
			maxHealth.setBaseValue(health);
			mob.setHealth((float) (mob.getHealth() * health / old));
		}
		if (mob.hasAttached(PrimordialData.MOB) && mob.getAttached(PrimordialData.MOB).rarity() == Rarity.LEGENDARY) {
			Legendary.track(mob);
		} else {
			// In settled land few modifiers can roll, but the boss is Legendary all the same.
			List<String> modifiers = MobModifiers.roll(mob, Danger.at(level, mob.blockPosition()), Rarity.LEGENDARY).modifiers();
			assign(mob, new MobData(Rarity.LEGENDARY, modifiers).withSpawn(mob.blockPosition()));
			mob.setHealth(mob.getMaxHealth());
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

	/** Stores the data and applies its health and modifiers. Uncommon and stronger mobs get a nameplate; a Legendary gets its own name, except bosses. Safe to call again on the same mob. */
	public static void assign(Mob mob, MobData data) {
		boolean boss = isBoss(mob);
		if (data.rarity() == Rarity.LEGENDARY && data.name().isEmpty() && !boss) {
			data = data.withName(Legendary.name(mob.getRandom()));
		}
		MobData old = mob.getAttached(PrimordialData.MOB);
		boolean ours = !mob.hasCustomName() || old != null && mob.getCustomName().equals(MobModifiers.nameplate(mob, old))
				|| KillerBunny.is(mob) && mob.getCustomName().equals(KillerBunny.NAME);
		mob.setAttached(PrimordialData.MOB, data);
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null && !boss) {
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
		// A Warden that may not despawn never digs back into the ground.
		if (data.rarity().compareTo(Rarity.RARE) >= 0 && !boss) {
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

	/** Damage of Uncommon and stronger attackers except bosses, for every kind of hit: melee, projectiles, explosions. */
	public static float scaleDamage(float amount, DamageSource source) {
		if (!(source.getEntity() instanceof Mob attacker) || isBoss(attacker)) {
			return amount;
		}
		MobData data = attacker.getAttached(PrimordialData.MOB);
		return data == null ? amount : (float) (amount * damageFactor(attacker, data.rarity(), source));
	}

	/**
	 * The rarity's multiplier, with weak and strong mobs' hits pulled toward their damage target, more the rarer they
	 * are. Every rarity hits at least damage_min_step harder than the one below.
	 */
	private static double damageFactor(Mob attacker, Rarity rarity, DamageSource source) {
		var config = PrimordialConfig.get();
		DamageTarget targets = config.damageTargets().get(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()).toString());
		boolean melee = source.is(ItemEffects.MELEE);
		double target = targets == null ? 0 : melee ? targets.meleeTarget() : source.is(DamageTypeTags.IS_PROJECTILE) ? targets.rangedTarget() : 0;
		double hit = target == 0 ? 0 : melee ? MobAbilities.damageWithoutSouls(attacker) : targets.rangedHit();
		double distance = target > 0 && hit > 0 ? target / hit : 1;
		double factor = 1;
		for (Rarity step : Rarity.values()) {
			if (step != Rarity.COMMON && step.compareTo(rarity) <= 0) {
				factor = Math.max(factor * (1 + config.danger().damageMinStep()), config.danger().damageMult(step) * Math.pow(distance, config.danger().damageEvening(step)));
			}
		}
		return factor;
	}
}
