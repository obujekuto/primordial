package obujekuto.primordial.loot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.HealthBeforeHit;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelDifference;

/**
 * Who earns a kill, and area fatigue. Every player who hurt a mob in its last {@value #CONTRIBUTION_TICKS} ticks
 * (themselves or through their tamed pet) is a contributor: each gets the kill XP for their own level and their own
 * roll for shards and modified items. Drops need the killing blow from a contributor and at least
 * {@code player_damage_share} of the mob's damage from contributors, never come from spawner mobs, and (unless
 * {@code gray_mob_drops}) not when the mob is gray to every contributor.
 */
public final class KillRules {
	private static final int CONTRIBUTION_TICKS = 200;

	private static final class Fight {
		/** Damage and game time of the last hit, per contributing player. */
		final Map<UUID, float[]> players = new HashMap<>();
		float playerDamage;
		float total;
		/** The fatigue multiplier, worked out once when the mob dies. */
		Double fatigue;
	}

	/** Kept until the mob is gone, so every death handler sees the same fight. */
	private static final Map<LivingEntity, Fight> FIGHTS = new WeakHashMap<>();

	private KillRules() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> record(victim, source, damageTaken));
		// AFTER_DAMAGE skips the hit that kills, so the killing blow is counted here
		ServerLivingEntityEvents.ALLOW_DEATH.register((victim, source, amount) -> {
			record(victim, source, amount);
			return true;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob mob && entity.level() instanceof ServerLevel level && tiresArea(mob, source)) {
				BlockPos at = where(mob);
				fatigue(level).add(at.getX(), at.getZ(), level.getGameTime(), PrimordialConfig.get().loot().fatigueRadius());
			}
		});
	}

	/**
	 * Kills that count toward area fatigue: leveled hostile mobs, outside raids, that a player or their pet killed or
	 * did most of the damage to. Animals, golems and mobs killed by other mobs don't tire an area.
	 */
	private static boolean tiresArea(Mob mob, DamageSource killingBlow) {
		if (!(mob instanceof Enemy) || !mob.hasAttached(PrimordialData.MOB) || mob instanceof Raider raider && raider.getCurrentRaid() != null) {
			return false;
		}
		Fight fight = FIGHTS.get(mob);
		return contributor(killingBlow.getEntity()) != null || fight != null && fight.playerDamage > fight.total / 2;
	}

	/** Where a mob's kill counts: where it spawned, or where it is. */
	private static BlockPos where(LivingEntity entity) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		return data != null && data.spawn().isPresent() ? data.spawn().get() : entity.blockPosition();
	}

	private static void record(LivingEntity victim, DamageSource source, float damageTaken) {
		if (!(victim instanceof Mob) || damageTaken <= 0) {
			return;
		}
		// overkill doesn't count: a one-shot can't outweigh the damage others did
		float dealt = HealthBeforeHit.dealt(victim, damageTaken);
		Fight fight = FIGHTS.computeIfAbsent(victim, v -> new Fight());
		ServerPlayer player = contributor(source.getEntity());
		if (player != null) {
			float[] hits = fight.players.computeIfAbsent(player.getUUID(), id -> new float[2]);
			hits[0] += dealt;
			hits[1] = victim.level().getGameTime();
			fight.playerDamage += dealt;
		}
		fight.total += dealt;
	}

	/** The player behind a hit: the attacker, or the owner of an attacking tamed pet. */
	private static ServerPlayer contributor(Entity attacker) {
		if (attacker instanceof ServerPlayer player) {
			return player;
		}
		return attacker instanceof TamableAnimal pet && pet.isTame() && pet.getOwner() instanceof ServerPlayer owner ? owner : null;
	}

	/** Players online in the mob's level who hurt it in the last {@value #CONTRIBUTION_TICKS} ticks. */
	public static List<ServerPlayer> contributors(LivingEntity mob) {
		Fight fight = FIGHTS.get(mob);
		if (fight == null || !(mob.level() instanceof ServerLevel level)) {
			return List.of();
		}
		long now = level.getGameTime();
		List<ServerPlayer> players = new ArrayList<>();
		fight.players.forEach((id, hits) -> {
			if (now - (long) hits[1] <= CONTRIBUTION_TICKS && level.getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive()) {
				players.add(player);
			}
		});
		return players;
	}

	/** The players who each earn a roll at the kill's shards and modified items; empty for none. Call while the mob is dying. */
	public static List<ServerPlayer> dropEarners(Mob mob, DamageSource killingBlow) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		Fight fight = FIGHTS.get(mob);
		if (data == null || fight == null || mob.hasAttached(PrimordialData.FROM_SPAWNER) || contributor(killingBlow.getEntity()) == null
				|| fight.playerDamage < fight.total * PrimordialConfig.get().loot().playerDamageShare()) {
			return List.of();
		}
		List<ServerPlayer> earners = contributors(mob);
		boolean gray = earners.stream().allMatch(player -> LevelDifference.of(data.level(), player.experienceLevel) == LevelDifference.GRAY);
		return gray && !PrimordialConfig.get().levels().grayMobDrops() ? List.of() : earners;
	}

	/** Drop and kill XP multiplier from recent kills around where the entity spawned; once per death. */
	public static double fatigueMultiplier(LivingEntity entity) {
		Fight fight = entity.isDeadOrDying() ? FIGHTS.get(entity) : null;
		if (fight != null && fight.fatigue != null) {
			return fight.fatigue;
		}
		if (!(entity.level() instanceof ServerLevel level)) {
			return 1;
		}
		LootConfig config = PrimordialConfig.get().loot();
		BlockPos at = where(entity);
		int kills = fatigue(level).count(at.getX(), at.getZ(), level.getGameTime(), config.fatigueRadius(), config.fatigueMinutes() * 1200L,
				AreaFatigue.zeroAt(config.fatiguePerKill()));
		double multiplier = AreaFatigue.multiplier(kills, config.fatiguePerKill());
		if (fight != null) {
			fight.fatigue = multiplier;
		}
		return multiplier;
	}

	private static AreaFatigue fatigue(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(AreaFatigue.TYPE);
	}
}
