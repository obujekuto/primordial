package obujekuto.primordial.loot;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobAttacks;

/**
 * Area fatigue from kills. A kill counts where the mob spawned, and only when a player (or their tamed pet) hurt it
 * recently, the same rule vanilla uses for kill XP and rare drops.
 */
public final class KillRules {
	/** The multiplier of a dying mob, worked out once so its XP and drops see the same value before its own kill counts. */
	private static final Map<LivingEntity, Double> DYING = new WeakHashMap<>();

	private KillRules() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob mob && entity.level() instanceof ServerLevel level && tiresArea(mob)) {
				BlockPos at = where(mob);
				LootConfig config = PrimordialConfig.get().loot();
				fatigue(level).add(at.getX(), at.getZ(), level.getGameTime(), config.fatigueRadius(), config.fatigueMinutes() * 1200L);
			}
		});
	}

	/** Kills that count toward area fatigue: hostile mobs with a rarity, outside raids, that a player hurt recently. */
	private static boolean tiresArea(Mob mob) {
		return mob instanceof Enemy && !MobAttacks.isSummon(mob) && mob.hasAttached(PrimordialData.MOB) && mob.getLastHurtByPlayer() != null
				&& !(mob instanceof Raider raider && raider.getCurrentRaid() != null);
	}

	/** Where a mob's kill counts: where it spawned, or where it is. */
	private static BlockPos where(LivingEntity entity) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		return data != null && data.spawn().isPresent() ? data.spawn().get() : entity.blockPosition();
	}

	/** Drop and kill XP multiplier from recent kills around where the entity spawned; once per death. */
	public static double fatigueMultiplier(LivingEntity entity) {
		Double cached = entity.isDeadOrDying() ? DYING.get(entity) : null;
		if (cached != null) {
			return cached;
		}
		if (!(entity.level() instanceof ServerLevel level)) {
			return 1;
		}
		LootConfig config = PrimordialConfig.get().loot();
		BlockPos at = where(entity);
		int kills = fatigue(level).count(at.getX(), at.getZ(), level.getGameTime(), config.fatigueRadius(), config.fatigueMinutes() * 1200L,
				AreaFatigue.zeroAt(config.fatiguePerKill()));
		double multiplier = AreaFatigue.multiplier(kills, config.fatiguePerKill());
		if (entity.isDeadOrDying()) {
			DYING.put(entity, multiplier);
		}
		return multiplier;
	}

	private static AreaFatigue fatigue(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(AreaFatigue.TYPE);
	}
}
