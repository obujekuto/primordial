package obujekuto.primordial.level;

import obujekuto.primordial.rarity.Rarity;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import obujekuto.primordial.level.zone.Zones;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.mob.MobModifiers;

/**
 * Gives every mob that can hurt a player a level the first time it enters a world, stores it, and scales
 * the mob from it: max health through an attribute modifier, damage dealt through {@link #scaleDamage}.
 */
public final class MobLevels {
	/** Non-hostile mobs that still get levels. Hostile mobs ({@link Enemy}) always do. */
	public static final TagKey<EntityType<?>> LEVELED = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("leveled"));
	/** Harmless neutral mobs: level-scaled health, but no damage scaling or modifiers. */
	public static final TagKey<EntityType<?>> HEALTH_ONLY = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("health_only"));

	static final Identifier HEALTH_MODIFIER = Primordial.id("level_health");
	/** Nameplates we wrote start with this, so they are rewritten while player-given names are kept. */
	public static final String NAMEPLATE_PREFIX = "Level ";

	private MobLevels() {
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && !mob.hasAttached(PrimordialData.MOB) && isLeveled(mob)
					&& PrimordialConfig.get().systems().levels()) {
				assign(mob, MobModifiers.roll(mob, rollLevel(level, mob)).withSpawn(mob.blockPosition()));
				mob.setHealth(mob.getMaxHealth());
				obujekuto.primordial.mob.ElementModels.match(mob, level);
				if (mob.getAttached(PrimordialData.MOB).rarity() == Rarity.EPIC && PrimordialConfig.get().rarity().epicSpawnWarning()) {
					Component warning = Component.empty().append(mob.getDisplayName()).append(" hunts nearby").withStyle(ChatFormatting.LIGHT_PURPLE);
					for (var player : level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, mob.getBoundingBox().inflate(EPIC_WARNING_RANGE))) {
						player.sendSystemMessage(warning);
					}
				}
			}
		});
		ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, params) -> {
			MobData data = previous.getAttached(PrimordialData.MOB);
			if (data != null) {
				assign(converted, data);
			}
		});
	}

	private static final double EPIC_WARNING_RANGE = 48;

	public static boolean isLeveled(Mob mob) {
		return mob instanceof Enemy || mob.typeHolder().is(LEVELED);
	}

	/** Stores the data and applies its scaling, modifiers and nameplate. Safe to call again on the same mob. */
	public static void assign(Mob mob, MobData data) {
		mob.setAttached(PrimordialData.MOB, data);
		AttributeInstance maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
		if (maxHealth != null) {
			double bonus = LevelsConfig.growth(PrimordialConfig.get().levels().mobHealthPerLevel(), data.level()) - 1;
			maxHealth.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_MODIFIER, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
		MobModifiers.apply(mob, data);
		if (!mob.hasCustomName() || mob.getCustomName().getString().startsWith(NAMEPLATE_PREFIX)) {
			mob.setCustomName(MobModifiers.nameplate(mob, data));
		}
	}

	/**
	 * A level rolled evenly within the zone's range at the mob's position, plus the depth bonus. Before the
	 * zone is worked out (rare: zones are kept ready around players), the distance curve stands in.
	 */
	public static int rollLevel(ServerLevel level, Mob mob) {
		return levelAt(level, mob.blockPosition(), mob.getRandom());
	}

	/** A level rolled at a position like a mob spawning there would get: also used for chest loot. */
	public static int levelAt(ServerLevel level, BlockPos pos, RandomSource random) {
		ChunkPos chunk = ChunkPos.containing(pos);
		int rolled = Zones.zoneAt(level, chunk.x(), chunk.z())
				.map(zone -> zone.minLevel() + (int) Math.round((zone.maxLevel() - zone.minLevel()) * depthShare(level, pos.getY(), random)))
				.orElseGet(() -> curveLevel(level.dimension(), pos.getX(), pos.getZ()));
		return Math.min(PrimordialConfig.get().player().maxLevel(), rolled);
	}

	/**
	 * Where in its zone's level range a mob at this height lands, from 0 (low end) to 1 (high end): 0 at sea level
	 * and above, 1 at the bottom of the world, give or take {@code depth_level_spread}.
	 */
	public static double depthShare(ServerLevel level, int y, RandomSource random) {
		double depth = Math.clamp((double) (level.getSeaLevel() - y) / Math.max(1, level.getSeaLevel() - level.getMinY()), 0, 1);
		return Math.clamp(depth + random.nextGaussian() * PrimordialConfig.get().levels().depthLevelSpread(), 0, 1);
	}


	/** Level from the distance curve of the dimension. */
	public static int curveLevel(ResourceKey<Level> dimension, double x, double z) {
		LevelsConfig config = PrimordialConfig.get().levels();
		int maxLevel = PrimordialConfig.get().player().maxLevel();
		if (dimension == Level.NETHER) {
			return curve(x, z, config.netherBase(), config.netherDistance(), maxLevel);
		}
		if (dimension == Level.END) {
			return curve(x, z, config.endBase(), config.endDistance(), maxLevel);
		}
		return curve(x, z, config.overworldBase(), config.overworldDistance(), maxLevel);
	}

	/** {@code clamp(base + (max − base) × distance / maxDistance)}, rounded like the Levels sheet. */
	static int curve(double x, double z, int base, int maxDistance, int maxLevel) {
		double distance = Math.sqrt(x * x + z * z);
		int level = (int) Math.round(base + (maxLevel - base) * distance / maxDistance);
		return Math.clamp(level, base, maxLevel);
	}

	/**
	 * Kill XP times {@code 1 + mob_xp_per_level × (level − 1)}, the rarity's reward multiplier, the level difference
	 * to the killing player, and area fatigue. Unleveled mobs get only area fatigue.
	 */
	public static int scaleExperience(int experience, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.entity.player.Player player) {
		if (experience == 0) {
			return 0;
		}
		double fatigue = KillRules.fatigueMultiplier(entity);
		MobData data = entity.getAttached(PrimordialData.MOB);
		if (data == null) {
			return (int) Math.round(experience * fatigue);
		}
		double multiplier = fatigue * (1 + PrimordialConfig.get().levels().mobXpPerLevel() * (data.level() - 1))
				* PrimordialConfig.get().rarity().rewardMult(data.rarity());
		if (player != null) {
			multiplier *= LevelDifference.xpMultiplier(data.level(), player.experienceLevel, PrimordialConfig.get().levels());
		}
		return (int) Math.round(experience * multiplier);
	}

	/** Damage multiplied by the attacker's level, for every kind of hit: melee, projectiles, explosions. */
	public static float scaleDamage(float amount, DamageSource source) {
		if (!(source.getEntity() instanceof Mob attacker) || attacker.typeHolder().is(HEALTH_ONLY)) {
			return amount;
		}
		MobData data = attacker.getAttached(PrimordialData.MOB);
		if (data == null) {
			return amount;
		}
		return (float) (amount * LevelsConfig.growth(PrimordialConfig.get().levels().mobDamagePerLevel(), data.level()));
	}
}
