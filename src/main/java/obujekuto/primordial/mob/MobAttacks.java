package obujekuto.primordial.mob;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.BreezeWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.rarity.ModifierRoll;

/**
 * Mob modifiers that borrow a vanilla mob's special attack: Fanged and Vexing (evoker), Illusory (illusioner), Booming
 * (warden), Gusting (breeze), Homing (shulker), Brewing (witch), Draconic (ender dragon) and Ramming (goat). All need the target in
 * sight, and a mob waits a moment between any two. Their damage is fixed: rarity, Brutal and the like don't add to it,
 * because most of it ignores armor. It only reaches the target and, when that is a player, other players.
 */
public final class MobAttacks {
	/** On fangs, projectiles and clouds these attacks made. Entity tags are saved with the entity. */
	private static final String ATTACK_TAG = "primordial_attack";
	/** On called vexes: they drop nothing, give no XP and don't tire the area. */
	private static final String SUMMON_TAG = "primordial_summon";

	/** Between any two attacks of one mob, so a Legendary doesn't use them all at once. */
	private static final int GAP_TICKS = 60;
	private static final int FANGS_EVERY_TICKS = 160;
	/** The evoker's sound comes this long before the first fang. */
	private static final int FANGS_WARNING_TICKS = 15;
	private static final double FANG_SPACING = 1.25;
	private static final int VEXES_EVERY_TICKS = 800;
	private static final int VEXES = 2;
	private static final int DECOYS_EVERY_TICKS = 600;
	private static final int DECOY_COUNT = 3;
	private static final int BOOM_EVERY_TICKS = 200;
	private static final int BOOM_CHARGE_TICKS = 34;
	private static final double BOOM_RANGE = 15;
	private static final double BOOM_KNOCKBACK = 1.25;
	private static final int BULLET_EVERY_TICKS = 240;
	private static final int POTION_EVERY_TICKS = 200;
	private static final int BREATH_EVERY_TICKS = 300;
	private static final int RAM_EVERY_TICKS = 160;
	private static final int RAM_WARNING_TICKS = 20;
	private static final int RAM_TICKS = 25;
	private static final double RAM_SPEED = 0.7;

	private record Boom(Mob caster, LivingEntity target, float damage, long at) {
	}

	private record Ram(Mob mob, LivingEntity target, double knockback, long at) {
	}

	private record Decoy(Mob original, long until) {
	}

	private static final Map<Mob, Map<String, Long>> CASTS = new WeakHashMap<>();
	private static final List<Boom> BOOMS = new ArrayList<>();
	private static final List<Ram> RAMS = new ArrayList<>();
	private static final Map<Mob, Vec3> RAM_DIRECTIONS = new WeakHashMap<>();
	private static final Map<Entity, Decoy> DECOYS = new HashMap<>();

	private MobAttacks() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(MobAttacks::allowDamage);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			BOOMS.removeIf(MobAttacks::boom);
			RAMS.removeIf(MobAttacks::ram);
			for (var entry : List.copyOf(DECOYS.entrySet())) {
				Mob original = entry.getValue().original();
				if (entry.getKey().isRemoved() || !original.isAlive() || original.isRemoved()
						|| original.level().getGameTime() >= entry.getValue().until()) {
					vanish(entry.getKey());
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			BOOMS.clear();
			RAMS.clear();
			DECOYS.clear();
		});
	}

	/** Once a second while the mob has a living target and isn't stunned, from {@link MobAbilities#tick}. */
	static void tick(Mob mob, LivingEntity target, ServerLevel level) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		if (data == null || data.modifiers().isEmpty() || !mob.getSensing().hasLineOfSight(target)) {
			return;
		}
		double distance = mob.distanceTo(target);
		for (ModifierRoll roll : data.modifiers()) {
			double value = roll.value();
			switch (roll.id()) {
				case "fanged" -> {
					if (distance <= value * FANG_SPACING && ready(mob, "fanged", FANGS_EVERY_TICKS)) {
						fangs(mob, target, (int) value, level);
					}
				}
				case "vexing" -> {
					if (level.getEntitiesOfClass(Vex.class, mob.getBoundingBox().inflate(32), vex -> vex.getOwner() == mob).isEmpty()
							&& ready(mob, "vexing", VEXES_EVERY_TICKS)) {
						vexes(mob, target, (int) Math.round(value * 20), level);
					}
				}
				case "illusory" -> {
					if (ready(mob, "illusory", DECOYS_EVERY_TICKS)) {
						decoys(mob, target, Math.round(value * 20), level);
					}
				}
				case "booming" -> {
					// a held target couldn't step behind something
					if (distance <= BOOM_RANGE && !Stun.stunned(target) && !target.hasEffect(MobEffects.LEVITATION) && ready(mob, "booming", BOOM_EVERY_TICKS)) {
						BOOMS.add(new Boom(mob, target, (float) value, level.getGameTime() + BOOM_CHARGE_TICKS));
						sound(mob, SoundEvents.WARDEN_SONIC_CHARGE, 2);
					}
				}
				case "gusting" -> {
					if (distance > 3 && distance < 20 && ready(mob, "gusting", 1200 / value)) {
						gust(mob, target, level);
					}
				}
				case "homing" -> {
					if (distance < 20 && !target.hasEffect(MobEffects.LEVITATION)
							&& level.getEntitiesOfClass(ShulkerBullet.class, mob.getBoundingBox().inflate(48), bullet -> bullet.getOwner() == mob).isEmpty()
							&& ready(mob, "homing", BULLET_EVERY_TICKS)) {
						ShulkerBullet bullet = new ShulkerBullet(level, mob, target, Direction.Axis.Y);
						bullet.addTag(ATTACK_TAG);
						level.addFreshEntity(bullet);
						sound(mob, SoundEvents.SHULKER_SHOOT, 1.5f);
					}
				}
				case "brewing" -> {
					Holder<MobEffect> effect = potionFor(target, distance);
					if (distance < 10 && effect != null && ready(mob, "brewing", POTION_EVERY_TICKS)) {
						throwPotion(mob, target, new MobEffectInstance(effect, (int) Math.round(value * 20)), level);
					}
				}
				case "draconic" -> {
					if (distance > 4 && distance < 20 && ready(mob, "draconic", BREATH_EVERY_TICKS)) {
						Vec3 toward = target.position().subtract(mob.getEyePosition()).normalize();
						DragonFireball ball = new DragonFireball(level, mob, toward);
						ball.setPos(mob.getEyePosition().add(toward));
						ball.addTag(ATTACK_TAG);
						level.addFreshEntity(ball);
						sound(mob, SoundEvents.ENDER_DRAGON_SHOOT, 1);
					}
				}
				case "ramming" -> {
					if (distance > 4 && distance < 12 && mob.onGround() && ready(mob, "ramming", RAM_EVERY_TICKS)) {
						RAMS.add(new Ram(mob, target, value, level.getGameTime() + RAM_WARNING_TICKS));
						sound(mob, SoundEvents.GOAT_PREPARE_RAM, 1.5f);
					}
				}
				default -> {
				}
			}
		}
	}

	/** Whether the attack is off cooldown and the mob used no other a moment ago; if so, it counts as used now. */
	static boolean ready(Mob mob, String attack, double cooldownTicks) {
		long now = mob.level().getGameTime();
		Map<String, Long> casts = CASTS.computeIfAbsent(mob, key -> new HashMap<>());
		if (casts.values().stream().anyMatch(at -> now - at < GAP_TICKS) || casts.containsKey(attack) && now - casts.get(attack) < cooldownTicks) {
			return false;
		}
		casts.put(attack, now);
		return true;
	}

	/** Whether the damage comes from something these attacks made. */
	static boolean isAttack(DamageSource source) {
		return source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(ATTACK_TAG);
	}

	/** These attacks' damage, a Booming mob's sonic boom included: nothing the attacker has scales it. */
	public static boolean fixedDamage(DamageSource source) {
		return isAttack(source) || source.is(DamageTypes.SONIC_BOOM) && !(source.getEntity() instanceof Warden);
	}

	public static boolean isSummon(Entity entity) {
		return entity.entityTags().contains(SUMMON_TAG);
	}

	public static boolean isDecoy(Entity entity) {
		return DECOYS.containsKey(entity);
	}

	/** The mob a decoy copies, or the mob itself. */
	static Mob original(Mob mob) {
		Decoy decoy = DECOYS.get(mob);
		return decoy == null ? mob : decoy.original();
	}

	/** Decoys burst when anything hurts them and hurt nobody; the attacks spare bystanders, so mobs don't turn on each other. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (isDecoy(victim)) {
			vanish(victim);
			return false;
		}
		if (source.getEntity() != null && isDecoy(source.getEntity())) {
			return false;
		}
		if (!isAttack(source) || !(source.getEntity() instanceof Mob caster)) {
			return true;
		}
		LivingEntity target = caster.getTarget();
		return victim == target || victim instanceof Player && (target == null || target instanceof Player);
	}

	/** Fanged: a line of evoker fangs toward the target, or two rings around the mob when it is close. */
	private static void fangs(Mob mob, LivingEntity target, int count, ServerLevel level) {
		sound(mob, SoundEvents.EVOKER_PREPARE_ATTACK, 1);
		double low = Math.min(target.getY(), mob.getY());
		double high = Math.max(target.getY(), mob.getY()) + 1;
		double toward = Math.atan2(target.getZ() - mob.getZ(), target.getX() - mob.getX());
		boolean close = mob.distanceToSqr(target) < 9;
		int inner = Math.min(5, count);
		for (int i = 0; i < count; i++) {
			double angle = !close ? toward : i < inner ? toward + Math.PI * 2 * i / inner : toward + Math.PI * 2 * (i - inner) / (count - inner);
			double reach = !close ? FANG_SPACING * (i + 1) : i < inner ? 1.5 : 2.5;
			int delay = !close ? i : i < inner ? 0 : 3;
			double x = mob.getX() + Math.cos(angle) * reach;
			double z = mob.getZ() + Math.sin(angle) * reach;
			// the floor nearest below the higher of the two, as the evoker finds it
			for (BlockPos pos = BlockPos.containing(x, high, z); pos.getY() >= Math.floor(low) - 1; pos = pos.below()) {
				if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
					VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
					double top = shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
					EvokerFangs fang = new EvokerFangs(level, x, pos.getY() + top, z, (float) angle, FANGS_WARNING_TICKS + delay, mob);
					fang.addTag(ATTACK_TAG);
					level.addFreshEntity(fang);
					break;
				}
			}
		}
	}

	/** Vexing: frail vexes that starve after the rank's time, as an evoker's do. */
	private static void vexes(Mob mob, LivingEntity target, int lifeTicks, ServerLevel level) {
		sound(mob, SoundEvents.EVOKER_PREPARE_SUMMON, 1);
		for (int i = 0; i < VEXES; i++) {
			BlockPos pos = mob.blockPosition().offset(mob.getRandom().nextInt(-2, 3), 1, mob.getRandom().nextInt(-2, 3));
			Vex vex = EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
			vex.snapTo(pos, 0, 0);
			vex.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.MOB_SUMMONED, null);
			vex.addTag(SUMMON_TAG);
			vex.setAttached(PrimordialData.MOB, MobData.COMMON);
			vex.getAttribute(Attributes.MAX_HEALTH).setBaseValue(4);
			vex.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
			vex.setHealth(4);
			vex.setOwner(mob);
			vex.setBoundOrigin(pos);
			vex.setLimitedLife(lifeTicks);
			vex.setTarget(target);
			level.addFreshEntity(vex);
		}
	}

	/**
	 * Illusory: copies that look like the mob and act like it, but do no damage and burst at the first hit. The mob
	 * trades places with one. They are never saved.
	 */
	private static void decoys(Mob mob, LivingEntity target, long ticks, ServerLevel level) {
		sound(mob, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1);
		cloud(mob, level);
		for (int i = 0; i < DECOY_COUNT; i++) {
			Mob decoy = (Mob) mob.getType().create(level, EntitySpawnReason.MOB_SUMMONED);
			decoy.setBaby(mob.isBaby());
			decoy.getAttribute(Attributes.SCALE).setBaseValue(mob.getAttributeValue(Attributes.SCALE));
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				decoy.setItemSlot(slot, mob.getItemBySlot(slot).copy());
				decoy.setDropChance(slot, 0);
			}
			decoy.setCanPickUpLoot(false);
			decoy.setCustomName(mob.getCustomName());
			decoy.setAttached(PrimordialData.MOB, MobData.COMMON);
			decoy.snapTo(mob.getX() + mob.getRandom().nextInt(-3, 4), mob.getY(), mob.getZ() + mob.getRandom().nextInt(-3, 4), mob.getYRot(), mob.getXRot());
			// not in a wall or over a drop, where the mob would trade places with it
			BlockPos ground = decoy.blockPosition().below();
			if (!level.noCollision(decoy) || !level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
				decoy.snapTo(mob.position());
			}
			decoy.setTarget(target);
			DECOYS.put(decoy, new Decoy(mob, level.getGameTime() + ticks));
			level.addFreshEntity(decoy);
			if (i == 0 && !mob.isPassenger()) {
				Vec3 place = mob.position();
				mob.teleportTo(decoy.getX(), decoy.getY(), decoy.getZ());
				decoy.teleportTo(place.x, place.y, place.z);
			}
			cloud(decoy, level);
		}
	}

	private static void vanish(Entity decoy) {
		DECOYS.remove(decoy);
		if (!decoy.isRemoved() && decoy.level() instanceof ServerLevel level) {
			cloud(decoy, level);
			decoy.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE);
			decoy.discard();
		}
	}

	private static void cloud(Entity entity, ServerLevel level) {
		level.sendParticles(ParticleTypes.CLOUD, entity.getX(), entity.getY(0.5), entity.getZ(), 16, entity.getBbWidth() / 2, entity.getBbHeight() / 3,
				entity.getBbWidth() / 2, 0.02);
	}

	/** Booming: a charge the target hears, then the boom, unless the target got out of sight or reach. True when it is over. */
	private static boolean boom(Boom boom) {
		Mob caster = boom.caster();
		LivingEntity target = boom.target();
		if (!caster.isAlive() || caster.isRemoved() || Stun.stunned(caster) || !target.isAlive() || target.level() != caster.level()) {
			return true;
		}
		ServerLevel level = (ServerLevel) caster.level();
		Vec3 from = caster.position().add(0, caster.getBbHeight() * 0.6, 0);
		if (level.getGameTime() < boom.at()) {
			if (level.getGameTime() % 4 == 0) {
				level.sendParticles(ParticleTypes.SCULK_SOUL, from.x, from.y, from.z, 2, 0.3, 0.3, 0.3, 0.02);
			}
			return false;
		}
		if (caster.distanceTo(target) > BOOM_RANGE || !caster.hasLineOfSight(target)) {
			return true;
		}
		Vec3 path = target.getEyePosition().subtract(from);
		Vec3 toward = path.normalize();
		for (int i = 1; i < path.length(); i++) {
			Vec3 at = from.add(toward.scale(i));
			level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		sound(caster, SoundEvents.WARDEN_SONIC_BOOM, 2);
		if (MobAbilities.abilityDamage(target, level, level.damageSources().sonicBoom(caster), boom.damage())) {
			double push = BOOM_KNOCKBACK * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			target.push(toward.x * push, 0.2 * push, toward.z * push);
			target.syncVelocity = true;
		}
		return true;
	}

	/** Gusting: a breeze's wind charge. */
	private static void gust(Mob mob, LivingEntity target, ServerLevel level) {
		BreezeWindCharge charge = EntityTypes.BREEZE_WIND_CHARGE.create(level, EntitySpawnReason.TRIGGERED);
		Vec3 toward = target.position().add(0, target.getBbHeight() * 0.3, 0).subtract(mob.getEyePosition());
		charge.setOwner(mob);
		charge.setPos(mob.getEyePosition().add(toward.normalize()));
		charge.addTag(ATTACK_TAG);
		charge.shoot(toward.x, toward.y, toward.z, 0.9f, 2);
		level.addFreshEntity(charge);
		sound(mob, SoundEvents.BREEZE_SHOOT, 1.5f);
	}

	/** Brewing throws what a witch would, without Harming: Slowness from afar, then Poison, then Weakness; none twice. */
	private static Holder<MobEffect> potionFor(LivingEntity target, double distance) {
		List<Holder<MobEffect>> order = distance >= 6 ? List.of(MobEffects.SLOWNESS, MobEffects.POISON, MobEffects.WEAKNESS)
				: List.of(MobEffects.POISON, MobEffects.WEAKNESS, MobEffects.SLOWNESS);
		return order.stream().filter(effect -> !target.hasEffect(effect)).findFirst().orElse(null);
	}

	private static void throwPotion(Mob mob, LivingEntity target, MobEffectInstance effect, ServerLevel level) {
		ItemStack potion = new ItemStack(Items.SPLASH_POTION);
		potion.set(DataComponents.POTION_CONTENTS, PotionContents.EMPTY.withEffectAdded(effect));
		double x = target.getX() + target.getDeltaMovement().x - mob.getX();
		double z = target.getZ() + target.getDeltaMovement().z - mob.getZ();
		double distance = Math.sqrt(x * x + z * z);
		Projectile.spawnProjectileUsingShoot(ThrownSplashPotion::new, level, potion, mob, x, target.getEyeY() - 1.1 - mob.getY() + distance * 0.2, z,
				distance <= 2 ? 0.45f : 0.75f, 4).addTag(ATTACK_TAG);
		sound(mob, SoundEvents.WITCH_THROW, 1);
	}

	/** A Draconic fireball lands: a cloud of dragon's breath that stays for the rank's time. False for a dragon's own. */
	public static boolean breath(DragonFireball ball) {
		if (!ball.entityTags().contains(ATTACK_TAG) || !(ball.level() instanceof ServerLevel level)) {
			return false;
		}
		if (ball.getOwner() instanceof Mob caster) {
			AreaEffectCloud cloud = new AreaEffectCloud(level, ball.getX(), ball.getY(), ball.getZ());
			cloud.setOwner(caster);
			cloud.setCustomParticle(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1));
			cloud.setRadius(2.5f);
			cloud.setDuration((int) Math.round(MobModifiers.value(caster, "draconic") * 20));
			cloud.addEffect(new MobEffectInstance(MobEffects.INSTANT_DAMAGE, 1, 0));
			cloud.addTag(ATTACK_TAG);
			level.addFreshEntity(cloud);
			level.levelEvent(2006, ball.blockPosition(), 1);
		}
		ball.discard();
		return true;
	}

	/** Ramming: a snort, then a straight charge that ends at a wall, at the target or after a while. True when it is over. */
	private static boolean ram(Ram ram) {
		Mob mob = ram.mob();
		LivingEntity target = ram.target();
		if (!mob.isAlive() || mob.isRemoved() || Stun.stunned(mob) || !target.isAlive() || target.level() != mob.level()) {
			RAM_DIRECTIONS.remove(mob);
			return true;
		}
		ServerLevel level = (ServerLevel) mob.level();
		long ticks = level.getGameTime() - ram.at();
		if (ticks < 0) {
			mob.getNavigation().stop();
			mob.getLookControl().setLookAt(target);
			return false;
		}
		Vec3 toward = RAM_DIRECTIONS.computeIfAbsent(mob, key -> target.position().subtract(mob.position()).multiply(1, 0, 1).normalize());
		if (mob.getBoundingBox().inflate(0.3).intersects(target.getBoundingBox())) {
			// a raised shield takes half the push
			double power = mob.doHurtTarget(level, target) ? ram.knockback() : ram.knockback() / 2;
			target.knockback(power, -toward.x, -toward.z, level.damageSources().mobAttack(mob), 0);
			target.syncVelocity = true;
			sound(mob, SoundEvents.GOAT_RAM_IMPACT, 1.5f);
			RAM_DIRECTIONS.remove(mob);
			return true;
		}
		if (ticks > RAM_TICKS || ticks > 1 && mob.horizontalCollision) {
			RAM_DIRECTIONS.remove(mob);
			return true;
		}
		mob.setDeltaMovement(toward.x * RAM_SPEED, mob.getDeltaMovement().y, toward.z * RAM_SPEED);
		return false;
	}

	private static void sound(Mob mob, SoundEvent sound, float volume) {
		mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, mob.getSoundSource(), volume, 1);
	}
}
