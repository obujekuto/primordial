package obujekuto.primordial.loot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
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
	}

	private static final Map<LivingEntity, Fight> FIGHTS = new WeakHashMap<>();
	private static final Map<ResourceKey<Level>, AreaFatigue> FATIGUE = new HashMap<>();

	private KillRules() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (victim instanceof Mob && damageTaken > 0) {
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
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob) {
				LootConfig config = PrimordialConfig.get().loot();
				fatigue(entity.level()).add(entity.getX(), entity.getZ(), entity.level().getGameTime(), config.fatigueRadius());
				FIGHTS.remove(entity);
			}
		});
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

	/** Drop and kill XP multiplier from recent kills around the entity. */
	public static double fatigueMultiplier(LivingEntity entity) {
		LootConfig config = PrimordialConfig.get().loot();
		int kills = fatigue(entity.level()).count(entity.getX(), entity.getZ(), entity.level().getGameTime(),
				config.fatigueRadius(), config.fatigueMinutes() * 1200L);
		return AreaFatigue.multiplier(kills, config.fatiguePerKill());
	}

	private static AreaFatigue fatigue(Level level) {
		return FATIGUE.computeIfAbsent(level.dimension(), d -> new AreaFatigue());
	}
}
