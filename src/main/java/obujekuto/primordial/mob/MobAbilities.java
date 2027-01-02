package obujekuto.primordial.mob;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.brewing.EffectStrengths;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Mob modifiers after Path of Exile 2's: auras (Hindering, Fatiguing, Rallying, Grievous, Warding), fight changers (Stunning,
 * Enraging, Precise, Elusive, Ethereal, Sundering, Devouring, Healer) and ranged ones (Volley, Bombardier,
 * Stormcaller). Vanilla mobs' special attacks are in {@link MobAttacks}. None of them place or break blocks or start fires.
 */
public final class MobAbilities {
	/** Tags on projectiles this class made, so they aren't handled twice and Bombardier fireballs can't burn. */
	public static final String BOMBARD_TAG = "primordial_bombard";
	private static final String VOLLEY_TAG = "primordial_volley";
	private static final int ENRAGE_EVERY_TICKS = 180;
	private static final int WARD_EVERY_TICKS = 300;
	private static final int HEAL_COOLDOWN_TICKS = 200;
	private static final int STORM_EVERY_TICKS = 240;
	/** The marker shows this long before the bolt lands, time enough to step out. */
	private static final int STORM_DELAY_TICKS = 35;
	private static final double GRIEVOUS_CAP = 0.5;
	private static final int DEVOUR_MAX_SOULS = 10;
	private static final double DEVOUR_RANGE = 12;
	private static final double ALLY_RANGE = 8;

	private record Strike(ServerLevel level, Vec3 at, Mob caster, long when) {
	}

	private static final Map<Mob, Long> LAST_HEAL = new WeakHashMap<>();
	private static final Map<Mob, Integer> SOULS = new WeakHashMap<>();
	/** Game time until which a player can't heal above half health. */
	private static final Map<Player, Long> GRIEVED = new WeakHashMap<>();
	/** When each player last saw the elder guardian's ghost from a Fatiguing mob. */
	private static final Map<ServerPlayer, Long> GHOST_SEEN = new WeakHashMap<>();
	private static final int GHOST_EVERY_TICKS = 1200;
	private static final List<Strike> STRIKES = new ArrayList<>();
	/** Game time of a Precise crit, shown once the hit lands. */
	private static final Map<LivingEntity, Long> PRECISE_AT = new WeakHashMap<>();
	/** Set while a bolt or Bombardier fireball deals its damage: on-hit modifiers and elements don't follow it. */
	private static final ThreadLocal<Boolean> ABILITY_HIT = ThreadLocal.withInitial(() -> false);

	private MobAbilities() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STRIKES.clear());
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(MobAbilities::allowDamage);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> preciseParticles(victim));
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> preciseParticles(victim));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (blocked || damageTaken <= 0 || source.is(obujekuto.primordial.item.Elements.ELEMENT) || abilityHit(source)) {
				return;
			}
			if (source.getEntity() instanceof LivingEntity biter && (biter instanceof Player || biter instanceof net.minecraft.world.entity.animal.wolf.Wolf)
					&& !source.is(net.minecraft.world.damagesource.DamageTypes.THORNS) && source.getWeaponItem() != null
					&& obujekuto.primordial.item.ItemEffects.value(source.getWeaponItem(), "stunning") > biter.getRandom().nextDouble()) {
				Stun.apply(victim);
			}
			if (source.getEntity() instanceof Mob attacker) {
				double stunning = MobModifiers.value(attacker, "stunning");
				if (stunning > 0 && attacker.getRandom().nextDouble() < stunning) {
					Stun.apply(victim);
				}
				double sundering = MobModifiers.value(attacker, "sundering");
				if (sundering > 0 && victim instanceof Player player) {
					for (EquipmentSlot slot : EquipmentSlot.VALUES) {
						if (slot.isArmor()) {
							player.getItemBySlot(slot).hurtAndBreak((int) sundering, player, slot);
						}
					}
				}
			}
			if (victim instanceof Mob mob && victim.isAlive()) {
				heal(mob);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Mob && entity.level() instanceof ServerLevel level) {
				for (Mob devourer : level.getEntitiesOfClass(Mob.class, entity.getBoundingBox().inflate(DEVOUR_RANGE),
						mob -> mob.isAlive() && MobModifiers.value(mob, "devouring") > 0)) {
					devour(devourer, level);
				}
			}
		});
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof AbstractArrow arrow && arrow.tickCount == 0 && !arrow.entityTags().contains(VOLLEY_TAG)
					&& arrow.getOwner() instanceof Mob owner && MobModifiers.value(owner, "volley") > 0) {
				volley(arrow, owner, level);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Iterator<Strike> it = STRIKES.iterator(); it.hasNext(); ) {
				Strike strike = it.next();
				long now = strike.level().getGameTime();
				if (now >= strike.when()) {
					it.remove();
					strike(strike);
				} else if ((strike.when() - now) % 5 == 0) {
					marker(strike);
				}
			}
		});
	}

	/** Once a second, from {@link MobModifiers#tick}: auras and timed abilities. */
	public static void tick(Mob mob) {
		if (!(mob.level() instanceof ServerLevel level) || Stun.stunned(mob)) {
			return;
		}
		long now = level.getGameTime();
		double hindering = MobModifiers.value(mob, "hindering");
		if (hindering > 0) {
			for (Player player : level.getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(hindering))) {
				player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, true, true), mob);
			}
		}
		double fatiguing = MobModifiers.value(mob, "fatiguing");
		if (fatiguing > 0) {
			for (Player player : level.getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(fatiguing))) {
				player.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 40, 1, true, true), mob);
				// the elder guardian's ghost and its sound, as often as one shows it
				if (player instanceof ServerPlayer seen && now - GHOST_SEEN.getOrDefault(seen, Long.MIN_VALUE / 2) >= GHOST_EVERY_TICKS) {
					GHOST_SEEN.put(seen, now);
					seen.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, 1));
				}
			}
		}
		double grievous = MobModifiers.value(mob, "grievous");
		if (grievous > 0) {
			for (Player player : level.getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(grievous))) {
				GRIEVED.put(player, now + 40);
			}
			level.sendParticles(ParticleTypes.CRIMSON_SPORE, mob.getX(), mob.getY(0.5), mob.getZ(), 12, grievous / 3, 0.4, grievous / 3, 0);
		}
		double rallying = MobModifiers.value(mob, "rallying");
		if (rallying > 0) {
			for (Mob ally : allies(mob, level, rallying)) {
				ally.addEffect(new MobEffectInstance(MobEffects.SPEED, 40, 0, true, true));
				ally.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 40, EffectStrengths.likeVanilla(MobEffects.STRENGTH), true, true));
			}
		}
		LivingEntity target = mob.getTarget();
		if (target == null || !target.isAlive()) {
			return;
		}
		double enraging = MobModifiers.value(mob, "enraging");
		if (enraging > 0 && mob.tickCount % ENRAGE_EVERY_TICKS < 20) {
			int ticks = (int) Math.round(enraging * 20);
			for (Holder<MobEffect> effect : List.of(MobEffects.STRENGTH, MobEffects.SPEED, MobEffects.RESISTANCE)) {
				mob.addEffect(new MobEffectInstance(effect, ticks, EffectStrengths.likeVanilla(effect), false, true));
			}
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 4, 0.3, 0.2, 0.3, 0);
		}
		double warding = MobModifiers.value(mob, "warding");
		if (warding > 0 && mob.tickCount % WARD_EVERY_TICKS < 20) {
			int amplifier = PrimordialConfig.get().combat().wardingAmplifier();
			for (Mob ally : allies(mob, level, ALLY_RANGE)) {
				if (ally == mob) {
					continue;
				}
				ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, (int) Math.round(warding * 20), amplifier, false, true));
				level.sendParticles(ParticleTypes.ENCHANT, ally.getX(), ally.getY(0.5), ally.getZ(), 12, 0.4, 0.5, 0.4, 0.2);
			}
		}
		double distance = mob.distanceTo(target);
		double bombardier = MobModifiers.value(mob, "bombardier");
		if (bombardier > 0 && distance > 4 && distance < 24 && mob.hasLineOfSight(target)
				&& MobAttacks.ready(mob, "bombardier", 1200 / bombardier)) {
			bombard(mob, target, level);
		}
		double stormcaller = MobModifiers.value(mob, "stormcaller");
		if (stormcaller > 0 && distance < 24 && mob.hasLineOfSight(target) && MobAttacks.ready(mob, "stormcaller", STORM_EVERY_TICKS)) {
			for (int i = 0; i < stormcaller; i++) {
				Vec3 at = target.position().add(i == 0 ? 0 : mob.getRandom().nextInt(-3, 4), 0, i == 0 ? 0 : mob.getRandom().nextInt(-3, 4));
				Strike strike = new Strike(level, at, mob, now + STORM_DELAY_TICKS);
				STRIKES.add(strike);
				marker(strike);
			}
			level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_ACTIVATE, mob.getSoundSource(), 0.8f, 1.8f);
		}
		MobAttacks.tick(mob, target, level);
	}

	/** While it lasts, Ethereal ignores attackers farther away than its range; Elusive dodges a share of hits. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == victim) {
			return true;
		}
		double ethereal = MobModifiers.value(victim, "ethereal");
		if (ethereal > 0 && MobBehaviours.ethereal(victim) && attacker.distanceTo(victim) > ethereal) {
			victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.ALLAY_HURT, victim.getSoundSource(), 0.6f, 0.6f);
			return false;
		}
		double elusive = MobModifiers.value(victim, "elusive");
		if (elusive > 0 && victim.getRandom().nextDouble() < elusive && victim.level() instanceof ServerLevel level) {
			level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.BREEZE_JUMP, victim.getSoundSource(), 0.6f, 1.4f);
			level.sendParticles(ParticleTypes.CLOUD, victim.getX(), victim.getY(0.5), victim.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
			return false;
		}
		return true;
	}

	/** Precise: a share of the mob's hits deal 1.5×, with the crit particles. */
	public static float precise(float amount, LivingEntity victim, DamageSource source) {
		if (source.getEntity() instanceof Mob attacker && MobModifiers.value(attacker, "precise") > attacker.getRandom().nextDouble()
				&& victim.level() instanceof ServerLevel level) {
			PRECISE_AT.put(victim, level.getGameTime());
			return amount * 1.5f;
		}
		return amount;
	}

	private static void preciseParticles(LivingEntity victim) {
		Long at = PRECISE_AT.remove(victim);
		if (at != null && at == victim.level().getGameTime() && victim.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.3, 0.3, 0.3, 0.2);
		}
	}

	/** Grievous: a player near a Grievous mob doesn't heal above half health. */
	public static float grievous(float amount, LivingEntity entity) {
		if (entity instanceof Player player && GRIEVED.getOrDefault(player, Long.MIN_VALUE) > player.level().getGameTime()) {
			return (float) Math.max(0, Math.min(amount, player.getMaxHealth() * GRIEVOUS_CAP - player.getHealth()));
		}
		return amount;
	}

	/** Healer: when hurt, heals the mobs around it by a share of their max health, then waits a while. */
	private static void heal(Mob mob) {
		double share = MobModifiers.value(mob, "healer");
		long now = mob.level().getGameTime();
		if (share <= 0 || !(mob.level() instanceof ServerLevel level) || now - LAST_HEAL.getOrDefault(mob, Long.MIN_VALUE / 2) < HEAL_COOLDOWN_TICKS) {
			return;
		}
		LAST_HEAL.put(mob, now);
		for (Mob ally : allies(mob, level, ALLY_RANGE)) {
			if (ally != mob) {
				ally.heal((float) (ally.getMaxHealth() * share));
				level.sendParticles(ParticleTypes.HEART, ally.getX(), ally.getY() + ally.getBbHeight(), ally.getZ(), 3, 0.3, 0.2, 0.3, 0);
			}
		}
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, mob.getSoundSource(), 1, 1.2f);
	}

	/** Devouring: each mob dying nearby adds a soul, up to ten: more damage. */
	private static void devour(Mob mob, ServerLevel level) {
		int souls = Math.min(DEVOUR_MAX_SOULS, SOULS.getOrDefault(mob, 0) + 1);
		SOULS.put(mob, souls);
		double perSoul = MobModifiers.value(mob, "devouring");
		set(mob, Attributes.ATTACK_DAMAGE, perSoul * souls, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY(0.6), mob.getZ(), 5, 0.3, 0.4, 0.3, 0.02);
	}

	/** The mob's attack damage before Devouring's bonus, which evening the damage out would otherwise take back. */
	static double damageWithoutSouls(Mob mob) {
		AttributeInstance damage = mob.getAttribute(Attributes.ATTACK_DAMAGE);
		if (damage == null) {
			return 0;
		}
		AttributeModifier souls = damage.getModifier(Primordial.id("mob.devouring"));
		return souls == null ? damage.getValue() : damage.getValue() / (1 + souls.amount());
	}

	private static void set(Mob mob, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double amount, AttributeModifier.Operation operation) {
		AttributeInstance instance = mob.getAttribute(attribute);
		if (instance != null) {
			instance.addOrReplacePermanentModifier(new AttributeModifier(Primordial.id("mob.devouring"), amount, operation));
		}
	}

	/** Volley: more arrows beside the one fired, fanned out a little. */
	private static void volley(AbstractArrow arrow, Mob owner, ServerLevel level) {
		arrow.addTag(VOLLEY_TAG);
		int extra = (int) MobModifiers.value(owner, "volley");
		Vec3 motion = arrow.getDeltaMovement();
		for (int i = 0; i < extra; i++) {
			float degrees = (i / 2 + 1) * 8 * (i % 2 == 0 ? 1 : -1);
			AbstractArrow copy = (AbstractArrow) arrow.getType().create(level, EntitySpawnReason.TRIGGERED);
			if (copy == null) {
				return;
			}
			// damage, effects, weapon and fire of the one fired
			copy.restoreFrom(arrow);
			copy.setUUID(UUID.randomUUID());
			copy.pickup = AbstractArrow.Pickup.DISALLOWED;
			copy.setDeltaMovement(motion.yRot((float) Math.toRadians(degrees)));
			level.addFreshEntity(copy);
		}
	}

	/** Bombardier: a small fireball lobbed at the target. It never burns blocks or targets (see SmallFireballMixin). */
	private static void bombard(Mob mob, LivingEntity target, ServerLevel level) {
		Vec3 from = mob.getEyePosition();
		Vec3 toward = target.getEyePosition().subtract(from).normalize();
		SmallFireball fireball = new SmallFireball(level, mob, toward);
		fireball.setPos(from.add(toward));
		fireball.addTag(BOMBARD_TAG);
		level.addFreshEntity(fireball);
		level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.BLAZE_SHOOT, mob.getSoundSource(), 1, 1);
	}

	/** A Bombardier fireball's hit: fire damage from its owner, no burning, no blocks touched. */
	public static void bombardHit(Projectile fireball, LivingEntity hit) {
		if (fireball.level() instanceof ServerLevel level && fireball.getOwner() instanceof Mob owner && hit != owner) {
			abilityDamage(hit, level, level.damageSources().fireball((net.minecraft.world.entity.projectile.hurtingprojectile.Fireball) fireball, owner), 5);
		}
	}

	/** Whether the damage comes from a bolt, a Bombardier fireball or one of {@link MobAttacks}. */
	public static boolean abilityHit(DamageSource source) {
		return ABILITY_HIT.get() || MobAttacks.isAttack(source);
	}

	static boolean abilityDamage(LivingEntity target, ServerLevel level, DamageSource source, float amount) {
		ABILITY_HIT.set(true);
		try {
			return target.hurtServer(level, source, amount);
		} finally {
			ABILITY_HIT.set(false);
		}
	}

	/** The spot a bolt will land: a ring of sparks. */
	private static void marker(Strike strike) {
		Vec3 at = strike.at();
		strike.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.1, at.z, 20, 0.6, 0.05, 0.6, 0.05);
	}

	/**
	 * Stormcaller: a bolt of particles and a crack of thunder heard nearby, no lightning entity, so no fire, no
	 * charged creepers and no server-wide thunder. Only players and the caster's target standing there are hit.
	 */
	private static void strike(Strike strike) {
		ServerLevel level = strike.level();
		Mob caster = strike.caster();
		if (!caster.isAlive()) {
			return;
		}
		Vec3 at = strike.at();
		for (int y = 0; y < 12; y++) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + y, at.z, 4, 0.1, 0.4, 0.1, 0.02);
		}
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, 12, 0.3, 0.6, 0.3, 0.05);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, caster.getSoundSource(), 1.5f, 1);
		for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, new AABB(BlockPos.containing(at)).inflate(1, 2, 1),
				entity -> entity.isAlive() && (entity == caster.getTarget() || entity instanceof Player player && !player.isCreative() && !player.isSpectator()))) {
			abilityDamage(hit, level, level.damageSources().mobAttack(caster), 6);
		}
	}

	/** Hostile mobs near the mob, itself included. */
	private static List<Mob> allies(Mob mob, ServerLevel level, double range) {
		return level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(range), other -> other instanceof Enemy && other.isAlive());
	}
}
