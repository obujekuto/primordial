package obujekuto.primordial.loot;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelDifference;

/**
 * Who earns a kill's shards and modified items, and area fatigue. A mob drops them only to a player who dealt the
 * killing blow and at least {@code player_damage_share} of its damage, never from a spawner, and (unless
 * {@code gray_mob_drops}) never when it is gray to that player.
 */
public final class KillRules {
	/** Damage each mob took: [from players, total]. */
	private static final Map<LivingEntity, float[]> DAMAGE = new WeakHashMap<>();
	private static final Map<ResourceKey<Level>, AreaFatigue> FATIGUE = new HashMap<>();

	private KillRules() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (victim instanceof Mob && damageTaken > 0) {
				float[] damage = DAMAGE.computeIfAbsent(victim, v -> new float[2]);
				if (source.getEntity() instanceof ServerPlayer) {
					damage[0] += damageTaken;
				}
				damage[1] += damageTaken;
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob) {
				LootConfig config = PrimordialConfig.get().loot();
				fatigue(entity.level()).add(entity.getX(), entity.getZ(), entity.level().getGameTime(), config.fatigueRadius());
				DAMAGE.remove(entity);
			}
		});
	}

	/** The player who earned the kill's drops, or null. Call while the mob is dying. */
	public static ServerPlayer dropEarner(Mob mob, DamageSource killingBlow) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		if (data == null || mob.hasAttached(PrimordialData.FROM_SPAWNER) || !(killingBlow.getEntity() instanceof ServerPlayer player)) {
			return null;
		}
		float[] damage = DAMAGE.get(mob);
		if (damage == null || damage[0] < damage[1] * PrimordialConfig.get().loot().playerDamageShare()) {
			return null;
		}
		boolean gray = LevelDifference.of(data.level(), player.experienceLevel) == LevelDifference.GRAY;
		return gray && !PrimordialConfig.get().levels().grayMobDrops() ? null : player;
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
