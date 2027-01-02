package obujekuto.primordial.mob;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Enemy;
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
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Mob modifiers that borrow a vanilla mob's special attack: Fanged and Vexing (evoker), Illusory (illusioner), Booming
 * (warden), Gusting (breeze), Homing (shulker), Brewing (witch), Draconic (ender dragon) and Ramming (goat), and its own: Slamming, Hooking and Howling. All need the target in
 * sight, and a mob waits a moment between any two. Their damage is fixed: rarity, Brutal and the like don't add to it,
 * because most of it ignores armor, except that Ramming and Slamming deal the mob's own hit. It only reaches the target and, when that is a player, other players.
 */
public final class MobAttacks {
	/** On fangs, projectiles and clouds these attacks made. Entity tags are saved with the entity. */
	static final String ATTACK_TAG = "primordial_attack";
	/** On called vexes: they drop nothing, give no XP and don't tire the area. */
	private static final String SUMMON_TAG = "primordial_summon";

	/** Between any two attacks of one mob, so a Legendary doesn't use them all at once. */
	private static final int GAP_TICKS = 60;
	private static final int FANGS_EVERY_TICKS = 160;
	/** An illager's spell takes this long: the mob stands still while colored swirls rise at its sides. */
	private static final int SPELL_TICKS = 20;
	private static final double FANG_SPACING = 1.25;
	private static final int VEXES_EVERY_TICKS = 800;
	private static final int VEXES = 2;
	private static final int MIRROR_EVERY_TICKS = 600;
	private static final int DECOY_COUNT = 4;
	private static final int BOOM_EVERY_TICKS = 200;
	private static final int BOOM_CHARGE_TICKS = 34;
	private static final double BOOM_RANGE = 15;
	private static final double BOOM_KNOCKBACK = 1.25;
	private static final int GUST_INHALE_TICKS = 15;
	private static final int BULLET_EVERY_TICKS = 240;
	private static final int POTION_EVERY_TICKS = 200;
	private static final int BREATH_EVERY_TICKS = 300;
	private static final int RAM_EVERY_TICKS = 160;
	private static final int RAM_WARNING_TICKS = 20;
	private static final int RAM_TICKS = 25;
	private static final double RAM_SPEED = 0.7;
	private static final int SLAM_EVERY_TICKS = 200;
	/** In the air this long, while the spot it will land on is marked. */
	private static final int SLAM_TICKS = 28;
	private static final double SLAM_HEIGHT = 5;
	private static final double SLAM_KNOCKBACK = 1.2;
	private static final int HOOK_EVERY_TICKS = 200;
	private static final int HOOK_WARNING_TICKS = 15;
	private static final int HOWL_EVERY_TICKS = 600;

	/** An attack being wound up: {@code during} runs each tick, {@code then} at the end unless the mob is stunned or either dies. */
	private record Cast(Mob mob, LivingEntity target, long at, Runnable during, Runnable then) {
	}

	private record Ram(Mob mob, LivingEntity target, double knockback, long at) {
	}

	private record Slam(Mob mob, LivingEntity target, Vec3 from, Vec3 at, double radius, long start) {
	}

	/** An Illusory mob's trick: its decoys and where each stands from the mob, until the game time or its invisibility ends. */
	private record Mirror(List<Mob> decoys, Vec3[] offsets, long until) {
	}

	private static final Map<Mob, Map<String, Long>> CASTS = new WeakHashMap<>();
	private static final List<Cast> WOUND_UP = new ArrayList<>();
	private static final List<Ram> RAMS = new ArrayList<>();
	private static final List<Slam> SLAMS = new ArrayList<>();
	private static final Map<Mob, Vec3> RAM_DIRECTIONS = new WeakHashMap<>();
	private static final Map<Mob, Mirror> MIRRORS = new HashMap<>();
	/** Each decoy and the mob it copies. */
	private static final Map<Entity, Mob> DECOYS = new HashMap<>();

	private MobAttacks() {
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(MobAttacks::allowDamage);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			WOUND_UP.removeIf(MobAttacks::windUp);
			RAMS.removeIf(MobAttacks::ram);
			SLAMS.removeIf(MobAttacks::slam);
			MIRRORS.entrySet().removeIf(entry -> mirror(entry.getKey(), entry.getValue()));
		});
		AttackEntityCallback.EVENT.register(MobAttacks::strikeThrough);
		// a player's hit on a hidden mob ends its trick, and the next one waits illusory_hit_cooldown_seconds instead of the rest of its usual time
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (source.getEntity() instanceof Player && MIRRORS.containsKey(victim)) {
				Mob mob = (Mob) victim;
				mob.removeEffect(MobEffects.INVISIBILITY);
				long wait = Math.round(PrimordialConfig.get().combat().illusoryHitCooldownSeconds() * 20);
				CASTS.get(mob).put("illusory", mob.level().getGameTime() - MIRROR_EVERY_TICKS + wait);
				cloud(mob, (ServerLevel) mob.level());
				sound(mob, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WOUND_UP.clear();
			RAMS.clear();
			SLAMS.clear();
			MIRRORS.clear();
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
		for (String id : data.modifiers()) {
			double value = MobModifiers.value(mob, id);
			switch (id) {
				case "fanged" -> {
					if (distance <= value * FANG_SPACING && ready(mob, "fanged", FANGS_EVERY_TICKS)) {
						spell(mob, target, SoundEvents.EVOKER_PREPARE_ATTACK, SoundEvents.EVOKER_CAST_SPELL, 0.4f, 0.3f, 0.35f,
								() -> fangs(mob, target, (int) value, level));
					}
				}
				case "vexing" -> {
					if (level.getEntitiesOfClass(Vex.class, mob.getBoundingBox().inflate(32), vex -> vex.getOwner() == mob).isEmpty()
							&& ready(mob, "vexing", VEXES_EVERY_TICKS)) {
						spell(mob, target, SoundEvents.EVOKER_PREPARE_SUMMON, SoundEvents.EVOKER_CAST_SPELL, 0.7f, 0.7f, 0.8f,
								() -> vexes(mob, target, (int) Math.round(value * 20), level));
					}
				}
				case "illusory" -> {
					if (!MIRRORS.containsKey(mob) && ready(mob, "illusory", MIRROR_EVERY_TICKS)) {
						spell(mob, target, SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundEvents.ILLUSIONER_CAST_SPELL, 0.3f, 0.3f, 0.8f,
								() -> disappear(mob, (int) Math.round(value * 20), level));
					}
				}
				case "booming" -> {
					// a held target couldn't step behind something
					if (distance <= BOOM_RANGE && !Stun.stunned(target) && !target.hasEffect(MobEffects.LEVITATION) && ready(mob, "booming", BOOM_EVERY_TICKS)) {
						sound(mob, SoundEvents.WARDEN_SONIC_CHARGE, 3);
						windUp(mob, target, BOOM_CHARGE_TICKS, () -> {
							// souls at the chest, for the warden's opening one
							if (level.getGameTime() % 4 == 0) {
								level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY(0.6), mob.getZ(), 2, 0.3, 0.3, 0.3, 0.02);
							}
						}, () -> boom(mob, target, (float) value, level));
					}
				}
				case "gusting" -> {
					if (distance > 3 && distance < 20 && ready(mob, "gusting", 1200 / value)) {
						sound(mob, SoundEvents.BREEZE_INHALE, 1);
						windUp(mob, target, GUST_INHALE_TICKS, () -> {
						}, () -> gust(mob, target, level));
					}
				}
				case "homing" -> {
					if (distance < 20 && !target.hasEffect(MobEffects.LEVITATION)
							&& level.getEntitiesOfClass(ShulkerBullet.class, mob.getBoundingBox().inflate(48), bullet -> bullet.getOwner() == mob).isEmpty()
							&& ready(mob, "homing", BULLET_EVERY_TICKS)) {
						ShulkerBullet bullet = new ShulkerBullet(level, mob, target, Direction.Axis.Y);
						bullet.addTag(ATTACK_TAG);
						level.addFreshEntity(bullet);
						sound(mob, SoundEvents.SHULKER_SHOOT, 2);
					}
				}
				case "brewing" -> {
					Holder<MobEffect> effect = potionFor(target, distance);
					if (distance < 10 && effect != null && ready(mob, "brewing", POTION_EVERY_TICKS)) {
						throwPotion(mob, target, new MobEffectInstance(effect, (int) Math.round(value * 20), obujekuto.primordial.brewing.EffectStrengths.likeVanilla(effect)), level);
					}
				}
				case "draconic" -> {
					if (distance > 4 && distance < 20 && ready(mob, "draconic", BREATH_EVERY_TICKS)) {
						Vec3 toward = target.position().subtract(mob.getEyePosition()).normalize();
						DragonFireball ball = new DragonFireball(level, mob, toward);
						ball.setPos(mob.getEyePosition().add(toward));
						ball.addTag(ATTACK_TAG);
						level.addFreshEntity(ball);
						level.levelEvent(null, LevelEvent.SOUND_DRAGON_FIREBALL, mob.blockPosition(), 0);
					}
				}
				case "ramming" -> {
					if (distance > 4 && distance < 12 && mob.onGround() && ready(mob, "ramming", RAM_EVERY_TICKS)) {
						RAMS.add(new Ram(mob, target, value, level.getGameTime() + RAM_WARNING_TICKS));
						sound(mob, SoundEvents.GOAT_PREPARE_RAM, 1.5f);
					}
				}
				case "slamming" -> {
					if (distance > 3 && distance < 12 && mob.onGround() && !mob.isPassenger() && target.onGround() && ready(mob, "slamming", SLAM_EVERY_TICKS)) {
						SLAMS.add(new Slam(mob, target, mob.position(), target.position(), value, level.getGameTime()));
						sound(mob, SoundEvents.MACE_SMASH_AIR, 1.5f);
					}
				}
				case "hooking" -> {
					if (distance > 4 && distance <= value && ready(mob, "hooking", HOOK_EVERY_TICKS)) {
						sound(mob, SoundEvents.FISHING_BOBBER_THROW, 1.5f);
						windUp(mob, target, HOOK_WARNING_TICKS, () -> line(mob, target, level), () -> hook(mob, target, value));
					}
				}
				case "howling" -> {
					if (ready(mob, "howling", HOWL_EVERY_TICKS)) {
						howl(mob, target, value, level);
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

	/** A Vexing mob's vexes and a Summoner's copies: no loot, no XP. */
	public static boolean isSummon(Entity entity) {
		return entity.entityTags().contains(SUMMON_TAG) || entity.entityTags().contains(MobBehaviours.COPY_TAG);
	}

	public static boolean isDecoy(Entity entity) {
		return DECOYS.containsKey(entity);
	}

	/** The mob a decoy copies, or the mob itself. */
	public static Mob original(Mob mob) {
		return DECOYS.getOrDefault(mob, mob);
	}

	/** The attacks spare bystanders, so mobs don't turn on each other. */
	private static boolean allowDamage(LivingEntity victim, DamageSource source, float amount) {
		if (!isAttack(source) || !(source.getEntity() instanceof Mob caster)) {
			return true;
		}
		LivingEntity target = caster.getTarget();
		return victim == target || victim instanceof Player && (target == null || target instanceof Player);
	}

	/** Fanged: a line of evoker fangs toward the target, or two rings around the mob when it is close. */
	private static void fangs(Mob mob, LivingEntity target, int count, ServerLevel level) {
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
					EvokerFangs fang = new EvokerFangs(level, x, pos.getY() + top, z, (float) angle, delay, mob);
					fang.addTag(ATTACK_TAG);
					level.addFreshEntity(fang);
					break;
				}
			}
		}
	}

	/** Vexing: frail vexes that starve after the modifier's time, as an evoker's do. */
	private static void vexes(Mob mob, LivingEntity target, int lifeTicks, ServerLevel level) {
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
	 * Illusory, the illusioner's mirror spell: the mob turns invisible, with nothing in its hands or on it to see, among
	 * decoys that move as it does. Only the potion swirls of its invisibility tell where it is.
	 */
	private static void disappear(Mob mob, int ticks, ServerLevel level) {
		Mirror mirror = new Mirror(new ArrayList<>(), new Vec3[DECOY_COUNT], level.getGameTime() + ticks);
		scatter(mob, mirror, level);
		for (int i = 0; i < DECOY_COUNT; i++) {
			Mob decoy = (Mob) mob.getType().create(level, EntitySpawnReason.MOB_SUMMONED);
			// everything a client is told about the mob: age, variant, name, what an enderman carries
			decoy.getEntityData().assignValues(mob.getEntityData().getNonDefaultValues());
			decoy.setSharedFlagOnFire(false);
			decoy.setInvisible(false);
			decoy.setNoAi(true);
			decoy.setPermanentlyInvulnerable(true);
			decoy.getAttribute(Attributes.SCALE).setBaseValue(mob.getAttributeValue(Attributes.SCALE));
			for (EquipmentSlot slot : EquipmentSlot.VALUES) {
				decoy.setItemSlot(slot, mob.getItemBySlot(slot).copy());
			}
			decoy.setAttached(PrimordialData.MOB, MobData.COMMON);
			DECOYS.put(decoy, mob);
			mirror.decoys().add(decoy);
			follow(decoy, mob, mirror.offsets()[i]);
			level.addFreshEntity(decoy);
		}
		MIRRORS.put(mob, mirror);
		mob.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks));
		mob.setInvisible(true);
		showEquipment(mob, level, false);
	}

	/** Each tick the decoys follow the mob. Damage that isn't a player's pulls them into it, and a moment later they spread out anew. True when it is over. */
	private static boolean mirror(Mob mob, Mirror mirror) {
		ServerLevel level = (ServerLevel) mob.level();
		if (!mob.isAlive() || mob.isRemoved() || !mob.hasEffect(MobEffects.INVISIBILITY) || level.getGameTime() >= mirror.until()
				|| mirror.decoys().getFirst().level() != level) {
			mirror.decoys().forEach(decoy -> {
				DECOYS.remove(decoy);
				decoy.discard();
			});
			mob.removeEffect(MobEffects.INVISIBILITY);
			mob.setInvisible(false);
			showEquipment(mob, level, true);
			return true;
		}
		if (mob.hurtTime == mob.hurtDuration - 1) {
			Arrays.fill(mirror.offsets(), Vec3.ZERO);
		} else if (mob.hurtTime == 1) {
			scatter(mob, mirror, level);
		}
		for (int i = 0; i < DECOY_COUNT; i++) {
			Mob decoy = mirror.decoys().get(i);
			follow(decoy, mob, mirror.offsets()[i]);
			if (level.getGameTime() % 20 == 0) {
				MobModifiers.particles(decoy);
			}
		}
		return false;
	}

	/** New places for the decoys, up to 3 blocks away and at most one up, as the illusioner's take them. */
	private static void scatter(Mob mob, Mirror mirror, ServerLevel level) {
		var random = mob.getRandom();
		Arrays.setAll(mirror.offsets(), i -> new Vec3((random.nextInt(13) - 6) * 0.5, Math.max(0, random.nextInt(6) - 4), (random.nextInt(13) - 6) * 0.5));
		cloud(mob, level);
		sound(mob, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1);
	}

	private static void follow(Mob decoy, Mob mob, Vec3 offset) {
		decoy.snapTo(mob.getX() + offset.x, mob.getY() + offset.y, mob.getZ() + offset.z, mob.getYRot(), mob.getXRot());
		decoy.setYHeadRot(mob.getYHeadRot());
		decoy.setAggressive(mob.isAggressive());
		decoy.setGlowingTag(mob.isCurrentlyGlowing());
		if (decoy instanceof CrossbowAttackMob shooter) {
			shooter.setChargingCrossbow(mob.isUsingItem());
		}
	}

	/** A hidden mob swings: so do its decoys. */
	public static void decoySwing(LivingEntity mob, InteractionHand hand, SwingAnimation animation) {
		Mirror mirror = MIRRORS.get(mob);
		if (mirror != null) {
			mirror.decoys().forEach(decoy -> decoy.swing(hand, animation, false));
		}
	}

	/** Whether clients see the mob without its equipment, because it hides among its decoys. */
	public static boolean hidesEquipment(Entity entity) {
		return MIRRORS.containsKey(entity);
	}

	/** A hidden mob changed equipment: only its decoys show it. */
	public static void decoyEquipment(LivingEntity mob, ServerLevel level, List<Pair<EquipmentSlot, ItemStack>> items) {
		for (Mob decoy : MIRRORS.get(mob).decoys()) {
			items.forEach(item -> decoy.setItemSlot(item.getFirst(), item.getSecond().copy()));
			level.getChunkSource().sendToTrackingPlayers(decoy, new ClientboundSetEquipmentPacket(decoy.getId(), items));
		}
	}

	private static void showEquipment(Mob mob, ServerLevel level, boolean shown) {
		List<Pair<EquipmentSlot, ItemStack>> items = EquipmentSlot.VALUES.stream()
				.map(slot -> Pair.of(slot, shown ? mob.getItemBySlot(slot).copy() : ItemStack.EMPTY)).toList();
		level.getChunkSource().sendToTrackingPlayers(mob, new ClientboundSetEquipmentPacket(mob.getId(), items));
	}

	/** An illusioner's duplicates have no body, but a client aims at decoys: a swing at one reaches the mob if it stands behind. */
	private static InteractionResult strikeThrough(Player player, Level level, InteractionHand hand, Entity entity, EntityHitResult hit) {
		Mob mob = DECOYS.get(entity);
		if (mob == null) {
			return InteractionResult.PASS;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getViewVector(1).scale(player.entityInteractionRange()));
		if (!Stun.stunned(player) && mob.getBoundingBox().clip(eye, end).isPresent() && player.hasLineOfSight(mob)) {
			player.attack(mob);
		}
		return InteractionResult.FAIL;
	}

	static void cloud(Entity entity, ServerLevel level) {
		level.sendParticles(ParticleTypes.CLOUD, entity.getX(), entity.getY(0.5), entity.getZ(), 16, entity.getBbWidth() / 2, entity.getBbHeight() / 3,
				entity.getBbWidth() / 2, 0.02);
	}

	private static void windUp(Mob mob, LivingEntity target, int ticks, Runnable during, Runnable then) {
		WOUND_UP.add(new Cast(mob, target, mob.level().getGameTime() + ticks, during, then));
	}

	/** True when it is over. */
	private static boolean windUp(Cast cast) {
		Mob mob = cast.mob();
		if (!mob.isAlive() || mob.isRemoved() || Stun.stunned(mob) || !cast.target().isAlive() || cast.target().level() != mob.level()) {
			return true;
		}
		mob.getLookControl().setLookAt(cast.target());
		if (mob.level().getGameTime() < cast.at()) {
			cast.during().run();
			return false;
		}
		cast.then().run();
		return true;
	}

	/** An illager's spell: its sound, then colored swirls at both sides where its raised hands would be, then the spell. */
	private static void spell(Mob mob, LivingEntity target, SoundEvent prepare, SoundEvent done, float red, float green, float blue, Runnable then) {
		sound(mob, prepare, 1);
		windUp(mob, target, SPELL_TICKS, () -> {
			mob.getNavigation().stop();
			double angle = Math.toRadians(mob.yBodyRot) + Math.cos(mob.tickCount * 0.6662) * 0.25;
			for (int side = -1; side <= 1; side += 2) {
				((ServerLevel) mob.level()).sendParticles(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, red, green, blue),
						mob.getX() + Math.cos(angle) * mob.getBbWidth() * side, mob.getY(0.92), mob.getZ() + Math.sin(angle) * mob.getBbWidth() * side, 1, 0, 0, 0, 0);
			}
		}, () -> {
			then.run();
			sound(mob, done, 1);
		});
	}

	/** Booming: the boom, unless the target got out of sight or reach during the charge. */
	private static void boom(Mob caster, LivingEntity target, float damage, ServerLevel level) {
		if (caster.distanceTo(target) > BOOM_RANGE || !caster.hasLineOfSight(target)) {
			return;
		}
		Vec3 from = caster.position().add(0, caster.getBbHeight() * 0.6, 0);
		Vec3 path = target.getEyePosition().subtract(from);
		Vec3 toward = path.normalize();
		for (int i = 1; i < path.length() + 7; i++) {
			Vec3 at = from.add(toward.scale(i));
			level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		sound(caster, SoundEvents.WARDEN_SONIC_BOOM, 3);
		if (MobAbilities.abilityDamage(target, level, level.damageSources().sonicBoom(caster), damage)) {
			double push = BOOM_KNOCKBACK * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			target.push(toward.x * push, 0.2 * push, toward.z * push);
			target.syncVelocity = true;
		}
	}

	/** Gusting: a breeze's wind charge. */
	private static void gust(Mob mob, LivingEntity target, ServerLevel level) {
		BreezeWindCharge charge = EntityTypes.BREEZE_WIND_CHARGE.create(level, EntitySpawnReason.TRIGGERED);
		Vec3 toward = target.position().add(0, target.getBbHeight() * 0.3, 0).subtract(mob.getEyePosition());
		charge.setOwner(mob);
		charge.setPos(mob.getEyePosition().add(toward.normalize()));
		charge.addTag(ATTACK_TAG);
		charge.shoot(toward.x, toward.y, toward.z, 0.7f, 2);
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

	/** A Draconic fireball lands: a cloud of dragon's breath that stays for the modifier's time. False for a dragon's own. */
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
			// head down, as a goat's
			mob.lookAt(target, 180, 0);
			mob.setYHeadRot(mob.getYRot());
			mob.setXRot(45);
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
		boolean wall = ticks > 1 && mob.horizontalCollision;
		if (wall) {
			sound(mob, SoundEvents.GOAT_RAM_IMPACT, 1);
		}
		if (ticks > RAM_TICKS || wall) {
			RAM_DIRECTIONS.remove(mob);
			return true;
		}
		mob.setDeltaMovement(toward.x * RAM_SPEED, mob.getDeltaMovement().y, toward.z * RAM_SPEED);
		return false;
	}

	/** Slamming: a high leap onto the spot where the target stood, hitting everyone there as the mob's own hit. True when it is over. */
	private static boolean slam(Slam slam) {
		Mob mob = slam.mob();
		if (!mob.isAlive() || mob.isRemoved() || Stun.stunned(mob) || !(mob.level() instanceof ServerLevel level)) {
			return true;
		}
		long ticks = level.getGameTime() - slam.start();
		mob.resetFallDistance();
		if (ticks < SLAM_TICKS && !(ticks > SLAM_TICKS / 2 && mob.onGround())) {
			if (ticks % 4 == 0) {
				for (int i = 0; i < 24; i++) {
					double angle = Math.PI * 2 * i / 24;
					level.sendParticles(ParticleTypes.CRIT, slam.at().x + Math.cos(angle) * slam.radius(), slam.at().y + 0.1, slam.at().z + Math.sin(angle) * slam.radius(), 1, 0, 0, 0, 0);
				}
			}
			double next = (ticks + 1.0) / SLAM_TICKS;
			Vec3 step = slam.from().lerp(slam.at(), next).add(0, 4 * SLAM_HEIGHT * next * (1 - next), 0).subtract(mob.position());
			// behind a wall it falls behind: no faster than this to catch up
			mob.setDeltaMovement(step.length() > 1.5 ? step.normalize().scale(1.5) : step);
			return false;
		}
		// a wall or ceiling kept it from the spot
		if (!mob.position().closerThan(slam.at(), 2)) {
			return true;
		}
		mob.setDeltaMovement(Vec3.ZERO);
		level.levelEvent(LevelEvent.PARTICLES_SMASH_ATTACK, mob.getOnPos(), 750);
		sound(mob, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f);
		for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(slam.radius(), 1, slam.radius()),
				entity -> entity.isAlive() && entity.distanceToSqr(mob) <= slam.radius() * slam.radius()
						&& (entity == slam.target() || entity instanceof Player player && !player.isCreative() && !player.isSpectator()))) {
			mob.doHurtTarget(level, hit);
			hit.knockback(SLAM_KNOCKBACK, mob.getX() - hit.getX(), mob.getZ() - hit.getZ(), level.damageSources().mobAttack(mob), 0);
			hit.syncVelocity = true;
		}
		return true;
	}

	/** Hooking's line, from the mob to its target. A vanilla client only draws a fishing line from a player. */
	private static void line(Mob mob, LivingEntity target, ServerLevel level) {
		Vec3 from = mob.getEyePosition();
		Vec3 path = target.position().add(0, target.getBbHeight() / 2, 0).subtract(from);
		for (double at = 0.5; at < path.length(); at += 0.5) {
			Vec3 point = from.add(path.normalize().scale(at));
			level.sendParticles(new DustParticleOptions(0xE0E0E0, 0.5f), point.x, point.y, point.z, 1, 0, 0, 0, 0);
		}
	}

	/** Hooking: pulls the target next to the mob, unless it got out of sight or reach. */
	private static void hook(Mob mob, LivingEntity target, double range) {
		if (mob.distanceTo(target) > range || !mob.hasLineOfSight(target)) {
			return;
		}
		Vec3 path = mob.position().subtract(target.position());
		// air drag leaves about six times the speed as distance over the hop
		double speed = Math.max(0, path.horizontalDistance() - 2) / 6;
		double free = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		Vec3 pull = path.multiply(1, 0, 1).normalize().scale(speed * free).add(0, 0.4 * free, 0);
		target.setDeltaMovement(pull);
		target.syncVelocity = true;
		sound(mob, SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f);
	}

	/** Howling: every monster in reach that isn't fighting yet goes for the mob's target. */
	private static void howl(Mob mob, LivingEntity target, double range, ServerLevel level) {
		sound(mob, SoundEvents.RAVAGER_ROAR, 2);
		for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(range),
				other -> other != mob && other instanceof Enemy && other.isAlive() && other.getTarget() == null && !MobRarity.isBoss(other) && !isDecoy(other) && other.canAttack(target))) {
			other.setTarget(target);
			// piglins and their like choose targets by memory
			if (other.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
				other.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
			}
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, other.getX(), other.getY() + other.getBbHeight(), other.getZ(), 3, 0.3, 0.2, 0.3, 0);
		}
	}

	/** The sound at about its normal pitch, varied a little as vanilla does. */
	private static void sound(Mob mob, SoundEvent sound, float volume) {
		float pitch = 1 + (mob.getRandom().nextFloat() - mob.getRandom().nextFloat()) * 0.2f;
		mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, mob.getSoundSource(), volume, pitch);
	}
}
