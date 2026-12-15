package obujekuto.primordial.pet;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelDifference;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.mixin.pet.LivingEntityInvoker;
import obujekuto.primordial.player.PlayerConfig;
import obujekuto.primordial.player.PlayerLevels;
import obujekuto.primordial.rarity.Rarity;

/**
 * Tamed pets keep the level they had and level up like a player, up to max_level, from the full XP of every mob
 * they killed or hit within the last 10 seconds before it died. Leveling raises health and damage like any mob's.
 */
public final class PetLevels {
	private static final int ASSIST_TICKS = 200;
	/** Victim → the pets that hit it and the game time of their last hit. */
	private static final Map<LivingEntity, Map<TamableAnimal, Long>> HITS = new WeakHashMap<>();

	private PetLevels() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (source.getEntity() instanceof Wolf pet && pet.isTame() && pet != victim) {
				HITS.computeIfAbsent(victim, v -> new WeakHashMap<>()).put(pet, victim.level().getGameTime());
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			Map<TamableAnimal, Long> hits = HITS.remove(victim);
			if (hits == null || !(victim.level() instanceof ServerLevel level)) {
				return;
			}
			long now = level.getGameTime();
			int base = ((LivingEntityInvoker) victim).primordial$baseExperience(level);
			new HashMap<>(hits).forEach((pet, time) -> {
				if (now - time <= ASSIST_TICKS && pet.isAlive()) {
					addExperience(pet, experience(base, victim, pet));
				}
			});
		});
	}

	/** A newly tamed wolf keeps its level, or starts at level 1. Other pets can't fight, so they don't level. */
	public static void tamed(TamableAnimal pet) {
		if (!(pet instanceof Wolf)) {
			return;
		}
		if (!pet.hasAttached(PrimordialData.MOB)) {
			MobLevels.assign(pet, new MobData(1, Rarity.COMMON, List.of()));
		}
		if (pet.hasCustomName()) {
			named(pet, pet.getCustomName());
		}
	}

	/** A name given to a tame wolf goes after its level on the nameplate: "Level 12 Rex". */
	public static void named(Entity entity, Component name) {
		if (entity instanceof Wolf wolf && wolf.isTame() && name != null && !name.getString().startsWith(MobLevels.NAMEPLATE_PREFIX)) {
			MobData data = wolf.getAttached(PrimordialData.MOB);
			if (data != null) {
				wolf.setAttached(PrimordialData.PET_NAME, name.getString());
				wolf.setCustomName(MobModifiers.nameplate(wolf, data));
			}
		}
	}

	public static void addExperience(TamableAnimal pet, int amount) {
		MobData data = pet.getAttached(PrimordialData.MOB);
		if (data == null || amount <= 0) {
			return;
		}
		PlayerConfig config = PrimordialConfig.get().player();
		int level = data.level();
		int experience = data.experience() + amount;
		while (level < config.maxLevel() && experience >= xpNeeded(level, config)) {
			experience -= xpNeeded(level, config);
			level++;
		}
		if (level >= config.maxLevel()) {
			experience = 0;
		}
		if (level == data.level()) {
			pet.setAttached(PrimordialData.MOB, data.withLevel(level, experience));
			return;
		}
		float health = pet.getHealth() / pet.getMaxHealth();
		MobLevels.assign(pet, data.withLevel(level, experience));
		pet.setHealth(health * pet.getMaxHealth());
		if (pet.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner) {
			obujekuto.primordial.advancement.Advancements.petLevel(owner, level);
		}
	}

	/** Kill XP for a pet: like a player's, with the pet's own level deciding the level difference. */
	static int experience(int base, LivingEntity victim, TamableAnimal pet) {
		int unscaled = MobLevels.scaleExperience(base, victim, null);
		MobData victimData = victim.getAttached(PrimordialData.MOB);
		MobData petData = pet.getAttached(PrimordialData.MOB);
		if (victimData == null || petData == null) {
			return unscaled;
		}
		return (int) Math.round(unscaled * LevelDifference.xpMultiplier(victimData.level(), petData.level(), PrimordialConfig.get().levels()));
	}

	/** XP from one level to the next, the same curve as players. */
	static int xpNeeded(int level, PlayerConfig config) {
		if (level >= config.xpVanillaUntil()) {
			return PlayerLevels.xpNeeded(level, config);
		}
		return level >= 30 ? 9 * level - 158 : level >= 15 ? 5 * level - 38 : 2 * level + 7;
	}
}
