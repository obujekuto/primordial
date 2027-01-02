package obujekuto.primordial.mob;

import net.minecraft.core.particles.ParticleTypes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mixin.mob.CreeperAccessor;
import obujekuto.primordial.mixin.mob.MobAccessor;

/**
 * Mob modifiers that change behaviour: Blinking, Shrouded, Ethereal, Scorching and Summoner on the mob's tick or when hurt, Leaping's
 * leap goal, Charged creepers and Volatile death blasts. Rapid and Sharpshooter are in {@code MobMixin} and
 * {@code ProjectileMixin}.
 */
public final class MobBehaviours {
	/** Shrouded turns invisible again this long after it reappears. */
	private static final int SHROUD_COOLDOWN_TICKS = 200;
	/** On a Summoner's copies, saved with them: they are smaller, with this share of the health and damage. */
	static final String COPY_TAG = "primordial_copy";
	static final double COPY_STRENGTH = 0.5;
	private static final double COPY_SIZE = 0.7;
	/** Blinking only jumps to targets this far away, landing next to them. */
	private static final double BLINK_MIN_DISTANCE = 5;
	private static final double BLINK_MAX_DISTANCE = 16;

	/** Game time of each mob's last Blink, Shroud or Ethereal spell. */
	private static final Map<Mob, Long> LAST_BLINK = new WeakHashMap<>();
	private static final Map<Mob, Long> LAST_SHROUD = new WeakHashMap<>();
	private static final Map<LivingEntity, Long> LAST_ETHEREAL = new WeakHashMap<>();
	/** Volatile blasts go off this long after death, hissing and smoking, so players can step away. */
	private static final int VOLATILE_FUSE = 24;
	/** Scorching: how far apart burning spots are and how long they set a player on fire. */
	private static final double SCORCH_SPACING = 1;
	private static final float SCORCH_BURN_SECONDS = 3;
	/** Scorching mobs in a fight, until the game time. */
	private static final Map<Mob, Long> SCORCHING = new WeakHashMap<>();
	private static final List<Scorch> SCORCHES = new ArrayList<>();
	private static final List<Fuse> FUSES = new ArrayList<>();

	private record Fuse(ServerLevel level, LivingEntity source, Vec3 at, float power, long blowsAt) {
	}

	private record Scorch(ServerLevel level, Vec3 at, long until) {
	}

	private MobBehaviours() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			double power = MobModifiers.value(entity, "volatile");
			if (power > 0 && MobModifiers.killedByPlayer(entity) && entity.level() instanceof ServerLevel level) {
				level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.CREEPER_PRIMED, entity.getSoundSource(), 1, 0.8f);
				FUSES.add(new Fuse(level, entity, entity.position(), (float) power, level.getGameTime() + VOLATILE_FUSE));
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Fuse> it = FUSES.iterator(); it.hasNext(); ) {
				Fuse fuse = it.next();
				long now = fuse.level().getGameTime();
				if (now >= fuse.blowsAt()) {
					it.remove();
					fuse.level().explode(fuse.source(), fuse.at().x, fuse.at().y, fuse.at().z, fuse.power(), Level.ExplosionInteraction.NONE);
				} else if (now % 4 == 0) {
					fuse.level().sendParticles(ParticleTypes.SMOKE, fuse.at().x, fuse.at().y + 0.5, fuse.at().z, 6, 0.3, 0.3, 0.3, 0.02);
				}
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 5 == 0) {
				scorch();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			FUSES.clear();
			SCORCHES.clear();
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (victim instanceof Mob mob && victim.isAlive() && victim.getHealth() < victim.getMaxHealth() / 2) {
				summon(mob, source.getEntity() instanceof LivingEntity attacker ? attacker : null);
			}
		});
	}

	/** Also when a mob loads, since goals aren't saved. Leaping mobs leap at their target; Charged creepers are vanilla charged creepers, as lightning makes them. */
	public static void apply(Mob mob) {
		var goals = ((MobAccessor) mob).primordial$goalSelector();
		if (MobModifiers.has(mob, "leaping") && goals.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof LeapAtTargetGoal)) {
			goals.addGoal(3, new LeapAtTargetGoal(mob, 0.4f));
		}
		if (MobModifiers.has(mob, "hailing") && goals.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof HailingGoal)) {
			goals.addGoal(3, new HailingGoal(mob));
		}
		if (MobModifiers.has(mob, "charged") && mob instanceof Creeper creeper) {
			creeper.getEntityData().set(CreeperAccessor.primordial$poweredData(), true);
		}
	}

	/** Once a second, from {@link MobModifiers#tick}. */
	public static void tick(Mob mob) {
		LivingEntity target = mob.getTarget();
		if (target == null || !target.isAlive() || Stun.stunned(mob)) {
			return;
		}
		long now = mob.level().getGameTime();
		double blinking = MobModifiers.value(mob, "blinking");
		double distance = mob.distanceTo(target);
		if (blinking > 0 && distance > BLINK_MIN_DISTANCE && distance < BLINK_MAX_DISTANCE
				&& now - LAST_BLINK.getOrDefault(mob, Long.MIN_VALUE / 2) >= blinking * 20) {
			Vec3 from = mob.position();
			Vec3 toward = from.subtract(target.position()).normalize().scale(2);
			if (mob.randomTeleport(target.getX() + toward.x, target.getY() + 1, target.getZ() + toward.z, true, BlockTags.ENDERMAN_DOES_NOT_TELEPORT_TO)) {
				LAST_BLINK.put(mob, now);
				mob.level().playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, mob.getSoundSource(), 1, 1);
			}
		}
		if (MobModifiers.has(mob, "scorching")) {
			SCORCHING.put(mob, now + 25);
		}
		double shrouded = MobModifiers.value(mob, "shrouded");
		if (shrouded > 0 && now - LAST_SHROUD.getOrDefault(mob, Long.MIN_VALUE / 2) >= shrouded * 20 + SHROUD_COOLDOWN_TICKS) {
			LAST_SHROUD.put(mob, now);
			mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, (int) Math.round(shrouded * 20), 0, false, false));
		}
		if (MobModifiers.has(mob, "ethereal") && mob.level() instanceof ServerLevel level) {
			var config = PrimordialConfig.get().combat();
			if (now - LAST_ETHEREAL.getOrDefault(mob, Long.MIN_VALUE / 2) >= (config.etherealSeconds() + config.etherealCooldownSeconds()) * 20) {
				LAST_ETHEREAL.put(mob, now);
				mob.playSound(SoundEvents.VEX_CHARGE, 1, 0.7f);
			}
			if (ethereal(mob)) {
				level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY(0.5), mob.getZ(), 10, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0.02);
			}
		}
	}

	/** Whether an Ethereal mob is in one of its ethereal spells, when attackers far away can't hurt it. */
	static boolean ethereal(LivingEntity mob) {
		return mob.level().getGameTime() - LAST_ETHEREAL.getOrDefault(mob, Long.MIN_VALUE / 2) < PrimordialConfig.get().combat().etherealSeconds() * 20;
	}

	/** Scorching: the ground a mob walks on in a fight stays hot for a while, with flames, and sets players on fire. No fire blocks. */
	private static void scorch() {
		SCORCHING.forEach((mob, until) -> {
			long now = mob.level().getGameTime();
			if (now < until && mob.isAlive() && mob.onGround() && !mob.isInWater() && mob.level() instanceof ServerLevel level
					&& SCORCHES.stream().noneMatch(spot -> spot.level() == level && spot.at().closerThan(mob.position(), SCORCH_SPACING))) {
				SCORCHES.add(new Scorch(level, mob.position(), now + Math.round(MobModifiers.value(mob, "scorching") * 20)));
			}
		});
		SCORCHES.removeIf(spot -> {
			spot.level().sendParticles(ParticleTypes.FLAME, spot.at().x, spot.at().y + 0.1, spot.at().z, 3, 0.35, 0.05, 0.35, 0.01);
			for (Player player : spot.level().getEntitiesOfClass(Player.class, AABB.ofSize(spot.at(), 1.2, 1, 1.2))) {
				player.igniteForSeconds(SCORCH_BURN_SECONDS);
			}
			return spot.level().getGameTime() >= spot.until();
		});
	}

	/** Summoner: once, below half health, calls small copies of its kind with no modifiers, with the evoker's summoning sound. */
	private static void summon(Mob mob, LivingEntity attacker) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		int copies = (int) MobModifiers.value(mob, "summoner");
		if (data == null || data.summoned() || copies <= 0 || !(mob.level() instanceof ServerLevel level)) {
			return;
		}
		mob.setAttached(PrimordialData.MOB, data.withSummoned());
		mob.playSound(SoundEvents.EVOKER_PREPARE_SUMMON);
		for (int i = 0; i < copies; i++) {
			Mob copy = (Mob) mob.getType().create(level, EntitySpawnReason.MOB_SUMMONED);
			copy.snapTo(mob.getX() + mob.getRandom().nextInt(-2, 3), mob.getY(), mob.getZ() + mob.getRandom().nextInt(-2, 3), mob.getYRot(), 0);
			copy.finalizeSpawn(level, level.getCurrentDifficultyAt(copy.blockPosition()), EntitySpawnReason.MOB_SUMMONED, null);
			if (MobModifiers.isWitherArcher(mob) || MobModifiers.isSwordSkeleton(mob)) {
				copy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(mob.getMainHandItem().getItem()));
			}
			MobRarity.assign(copy, MobData.COMMON);
			copy.addTag(COPY_TAG);
			// it drops nothing, so a player's gear would be lost with it
			copy.setCanPickUpLoot(false);
			// vanilla may make it a jockey; the other mob would roll its own rarity and drop loot
			copy.getPassengers().forEach(Entity::discard);
			if (copy.getVehicle() != null) {
				copy.getVehicle().discard();
			}
			// a zombie may come out as a vanilla leader, with several times the health
			copy.getAttribute(Attributes.MAX_HEALTH).removeModifier(Identifier.withDefaultNamespace("leader_zombie_bonus"));
			copy.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(Primordial.id("copy"), COPY_STRENGTH - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			copy.getAttribute(Attributes.SCALE).addPermanentModifier(new AttributeModifier(Primordial.id("copy"), COPY_SIZE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			if (!level.noCollision(copy)) {
				copy.snapTo(mob.position());
			}
			copy.setHealth(copy.getMaxHealth());
			if (attacker != null) {
				copy.setTarget(attacker);
			}
			level.addFreshEntityWithPassengers(copy);
			MobAttacks.cloud(copy, level);
		}
	}
}
