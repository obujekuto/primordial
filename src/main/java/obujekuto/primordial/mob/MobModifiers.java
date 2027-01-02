package obujekuto.primordial.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.brewing.EffectStrengths;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.rarity.MobModifier;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Mob rarity and modifiers, rolled at spawn from the danger where the mob appears: attribute modifiers, on-hit effects, and the
 * defensive ones that tick (Regenerating, Shielded). Behaviours are in {@link MobBehaviours}.
 */
public final class MobModifiers {
	private record Stat(Holder<Attribute> attribute, AttributeModifier.Operation operation, double factor) {
	}

	/** Modifiers that are plain attribute changes. Hulking also grows the mob by half its health bonus. */
	private static final Map<String, List<Stat>> ATTRIBUTES = Map.of(
			"armored", List.of(new Stat(Attributes.ARMOR, AttributeModifier.Operation.ADD_VALUE, 1)),
			"hulking", List.of(new Stat(Attributes.MAX_HEALTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1),
					new Stat(Attributes.SCALE, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 0.5)),
			"unstoppable", List.of(new Stat(Attributes.KNOCKBACK_RESISTANCE, AttributeModifier.Operation.ADD_VALUE, 1)),
			"hasted", List.of(new Stat(Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1),
					new Stat(Attributes.FLYING_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1)),
			"leaping", List.of(new Stat(Attributes.JUMP_STRENGTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, 1)));

	private static final int LEGENDARY_RING = 12;
	private static final int LEGENDARY_SPARKS = 3;

	/** Modifiers that are a vanilla effect the mob always has. */
	private static final Map<String, Holder<MobEffect>> INNATE_EFFECTS = Map.of(
			"infested", MobEffects.INFESTED, "oozing", MobEffects.OOZING, "weaving", MobEffects.WEAVING, "wind_charged", MobEffects.WIND_CHARGED);

	/** On-hit modifiers that apply a vanilla effect for their value in seconds. */
	private static final Map<String, Holder<MobEffect>> HIT_EFFECTS = Map.of(
			"blinding", MobEffects.BLINDNESS,
			"weakening", MobEffects.WEAKNESS);

	/** Element modifiers: they roll as a mob's damage type, apart from its other modifiers. */
	public static final List<String> ELEMENTS = List.of("fiery", "venomous", "withering", "frostbitten");
	/** Mobs that always deal one element. */
	private static final Map<String, String> INNATE = Map.ofEntries(Map.entry("bogged", "venomous"), Map.entry("cave_spider", "venomous"),
			Map.entry("stray", "frostbitten"), Map.entry("frostbite", "frostbitten"), Map.entry("wither_skeleton", "withering"),
			Map.entry("wither", "withering"), Map.entry("blaze", "fiery"), Map.entry("magma_cube", "fiery"), Map.entry("ghast", "fiery"),
			Map.entry("husk", "fiery"), Map.entry("parched", "fiery"));
	/** Newer variants roll from their family's modifier column. */
	private static final Map<String, String> SAME_POOL = Map.of("frostbite", "zombie", "parched", "skeleton");
	private static final Map<String, ParticleOptions> PARTICLES = Map.of("fiery", ParticleTypes.FLAME, "venomous", ParticleTypes.ITEM_SLIME,
			"withering", ParticleTypes.SQUID_INK, "frostbitten", ParticleTypes.SNOWFLAKE);

	/** Shielded: the shield, a share of max health, refills 1 HP a second once the mob is unhit for 5 s. */
	private static final int SHIELD_REFILL_AFTER_TICKS = 100;

	/** Marking: until the game time, mobs deal this much more damage. */
	private record Mark(double bonus, long until) {
	}

	private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();

	/** The most modifiers a nameplate names in full, and how many it names when there are more. */
	private static final int FULL_NAME = 4;
	private static final int SHORT_NAME = 3;

	private MobModifiers() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (blocked || damageTaken <= 0 || source.is(obujekuto.primordial.item.Elements.ELEMENT)) {
				return;
			}
			if (source.getEntity() instanceof Mob attacker && !MobAbilities.abilityHit(source)) {
				onHit(attacker, victim, damageTaken);
			}
			double thorned = value(victim, "thorned");
			if (thorned > 0 && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
					&& !source.is(DamageTypeTags.AVOIDS_GUARDIAN_THORNS) && victim.level() instanceof ServerLevel level) {
				float cap = (float) (attacker.getMaxHealth() * PrimordialConfig.get().combat().thornedMaxFraction());
				attacker.hurtServer(level, level.damageSources().thorns(victim), Math.min(cap, (float) (damageTaken * thorned)));
			}
		});
	}

	/**
	 * Rarity by {@code danger} (0 to 1), with Rare and stronger chances also times {@code rareOdds} (area fatigue), then
	 * that many modifiers from the pool allowed for the mob's type. Always-Common mobs get none.
	 */
	public static MobData roll(Mob mob, double danger, double rareOdds, boolean legendary) {
		if (mob.typeHolder().is(MobRarity.ALWAYS_COMMON)) {
			return MobData.COMMON;
		}
		Rarity rarity = PrimordialConfig.get().rarity().rarity(danger, rareOdds, legendary, mob.getRandom().nextDouble());
		return roll(mob, danger, rarity);
	}

	/**
	 * Modifiers for a given rarity; the stored rarity drops to match when the mob allows fewer modifiers. An element
	 * never raises the rarity: a Common mob only gets one its kind always has, so a plain-looking mob doesn't burn
	 * or poison.
	 */
	public static MobData roll(Mob mob, double danger, Rarity rarity) {
		var config = PrimordialConfig.get();
		String path = EntityType.getKey(mob.getType()).getPath();
		String type = KillerBunny.is(mob) ? KillerBunny.MODIFIER_POOL : isWitherArcher(mob) ? "wither_skeleton_archer" : isSwordSkeleton(mob) ? "zombie" : SAME_POOL.getOrDefault(path, path);
		ThreadLocalRandom random = ThreadLocalRandom.current();
		int slots = rarity.rollCount(random);
		// the main element comes first, so it hits in full; Rare and Epic mobs may carry a second
		List<String> modifiers = new ArrayList<>();
		String main = INNATE.containsKey(path) ? INNATE.get(path) : slots > 0 ? rollElement(type, null, random) : null;
		if (main != null) {
			modifiers.add(main);
			String second = rarity.compareTo(Rarity.RARE) >= 0 ? rollElement(type, main, random) : null;
			if (second != null) {
				modifiers.add(second);
			}
		}
		// elements take the rarity's modifier slots, except one the mob's kind always has: that is part of what it is
		int elements = (int) modifiers.stream().filter(id -> !id.equals(INNATE.get(path))).count();
		List<MobModifier> pool = config.mobModifiers().values().stream().filter(modifier -> !ELEMENTS.contains(modifier.id())
				// it already throws ice balls
				&& !(modifier.id().equals("hailing") && mob.getType() == EntityTypes.FROSTBITE)).toList();
		List<String> others = ModifierRolls.roll(pool, type, Math.max(0, slots - elements), danger, random);
		modifiers.addAll(others);
		return new MobData(rarity.capped(Math.min(slots, elements + others.size())), modifiers);
	}

	/** Physical (none) at {@code physical_main_chance}, otherwise one of the elements the mob's type takes, evenly. */
	private static String rollElement(String type, String exclude, ThreadLocalRandom random) {
		var config = PrimordialConfig.get();
		if (random.nextDouble() < config.combat().physicalMainChance()) {
			return null;
		}
		List<String> allowed = ELEMENTS.stream().filter(id -> !id.equals(exclude) && config.mobModifiers().containsKey(id)
				&& config.mobModifiers().get(id).enabled() && config.mobModifiers().get(id).mobs().contains(type)).toList();
		return allowed.isEmpty() ? null : allowed.get(random.nextInt(allowed.size()));
	}

	/** The mob's main element modifier, or null when it hits physically. */
	public static String mainElement(Mob mob) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		return data == null ? null : data.modifiers().stream().filter(ELEMENTS::contains).findFirst().orElse(null);
	}

	/** Mobs with an element their kind doesn't usually have show it, a few particles a second. */
	private static void elementParticles(Mob mob) {
		String main = mainElement(MobAttacks.original(mob));
		if (main != null && !main.equals(INNATE.get(EntityType.getKey(mob.getType()).getPath())) && mob.level() instanceof ServerLevel level) {
			level.sendParticles(PARTICLES.get(main), mob.getX(), mob.getY(0.6), mob.getZ(), 2, mob.getBbWidth() / 3, mob.getBbHeight() / 4,
					mob.getBbWidth() / 3, 0.01);
		}
	}

	/**
	 * Once a second, an aura of big dust in the mob's rarity color that reads from a distance: Uncommon a single mote,
	 * Rare a cyan aura, Epic a denser magenta one, Legendary an orange ring at its feet and sparks rising through it.
	 * Sent only to players within 32 blocks; none while invisible.
	 */
	private static void rarityParticles(Mob mob) {
		MobData data = MobAttacks.original(mob).getAttached(PrimordialData.MOB);
		if (data == null || data.rarity() == Rarity.COMMON || !(mob.level() instanceof ServerLevel level)) {
			return;
		}
		double width = mob.getBbWidth();
		double height = mob.getBbHeight();
		int rgb = data.rarity().rgb();
		switch (data.rarity()) {
			case UNCOMMON -> level.sendParticles(new DustParticleOptions(rgb, 1), mob.getX(), mob.getY(0.5), mob.getZ(), 1, width / 2, height / 3, width / 2, 0);
			case RARE -> level.sendParticles(new DustParticleOptions(rgb, 1.5f), mob.getX(), mob.getY(0.5), mob.getZ(), 4, width / 2 + 0.2, height / 3, width / 2 + 0.2, 0);
			case EPIC -> level.sendParticles(new DustParticleOptions(rgb, 1.75f), mob.getX(), mob.getY(0.5), mob.getZ(), 8, width / 2 + 0.3, height / 3, width / 2 + 0.3, 0);
			default -> {
				DustParticleOptions ring = new DustParticleOptions(rgb, 2);
				double radius = width / 2 + 0.6;
				for (int i = 0; i < LEGENDARY_RING; i++) {
					double angle = Math.PI * 2 * i / LEGENDARY_RING;
					level.sendParticles(ring, mob.getX() + Math.cos(angle) * radius, mob.getY() + 0.1, mob.getZ() + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
				}
				// count 0 sends one particle drifting along (0, 1, 0); spread over the mob's height they read as rising sparks
				DustParticleOptions spark = new DustParticleOptions(rgb, 1);
				for (int i = 0; i < LEGENDARY_SPARKS; i++) {
					double angle = mob.getRandom().nextDouble() * Math.PI * 2;
					level.sendParticles(spark, mob.getX() + Math.cos(angle) * radius * 0.7, mob.getY() + mob.getRandom().nextDouble() * height,
							mob.getZ() + Math.sin(angle) * radius * 0.7, 0, 0, 1, 0, 1);
				}
			}
		}
	}

	/** Sets the modifiers' attributes (replacing earlier ones) and fills the Shielded shield. */
	public static void apply(Mob mob, MobData data) {
		for (var entry : ATTRIBUTES.entrySet()) {
			for (Stat stat : entry.getValue()) {
				AttributeInstance instance = mob.getAttribute(stat.attribute());
				if (instance != null) {
					instance.removeModifier(Primordial.id("mob." + entry.getKey()));
				}
			}
		}
		for (String id : data.modifiers()) {
			for (Stat stat : ATTRIBUTES.getOrDefault(id, List.of())) {
				AttributeInstance instance = mob.getAttribute(stat.attribute());
				if (instance != null) {
					instance.addPermanentModifier(new AttributeModifier(Primordial.id("mob." + id), value(mob, id) * stat.factor(), stat.operation()));
				}
			}
		}
		AttributeInstance maxAbsorption = mob.getAttribute(Attributes.MAX_ABSORPTION);
		maxAbsorption.removeModifier(Primordial.id("mob.shielded"));
		double shield = value(mob, "shielded") * mob.getMaxHealth();
		if (shield > 0) {
			maxAbsorption.addPermanentModifier(new AttributeModifier(Primordial.id("mob.shielded"), shield, AttributeModifier.Operation.ADD_VALUE));
		}
		mob.setAbsorptionAmount((float) shield);
		INNATE_EFFECTS.forEach((id, effect) -> {
			if (data.modifiers().contains(id)) {
				mob.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0, true, false));
			} else {
				mob.removeEffect(effect);
			}
		});
		MobBehaviours.apply(mob);
	}

	/**
	 * "Fiery Ethereal Zombie": the modifiers in white, then the mob in its rarity color. A Legendary
	 * mob shows its own name. Past {@value #FULL_NAME} modifiers only the first {@value #SHORT_NAME} are named:
	 * "Fiery Brutal Hasted +3 Zombie".
	 */
	public static MutableComponent nameplate(Mob mob, MobData data) {
		MutableComponent name = data.name().map(Component::literal)
				.orElseGet(() -> (KillerBunny.is(mob) ? KillerBunny.NAME : mob.getType().getDescription()).copy())
				.withStyle(data.rarity().color());
		if (data.modifiers().isEmpty()) {
			return name;
		}
		Map<String, MobModifier> pool = PrimordialConfig.get().mobModifiers();
		String innate = INNATE.get(EntityType.getKey(mob.getType()).getPath());
		List<String> shown = data.modifiers().stream().filter(id -> !id.equals(innate)).toList();
		if (shown.isEmpty()) {
			return name;
		}
		int named = shown.size() > FULL_NAME ? SHORT_NAME : shown.size();
		String more = named < shown.size() ? " +" + (shown.size() - named) + " " : " ";
		String list = shown.stream().limit(named).map(id -> pool.get(id).name()).collect(Collectors.joining(" ", "", more));
		return Component.literal(list).withStyle(ChatFormatting.WHITE).append(name);
	}

	/** The configured value of a modifier the entity has, or 0. */
	public static double value(LivingEntity entity, String modifier) {
		return has(entity, modifier) ? PrimordialConfig.get().mobModifiers().get(modifier).value() : 0;
	}

	/**
	 * Infested, Oozing, Weaving and Windcharged work by chance, always at 100%. Those that
	 * go off on death ({@code onDeath}) only do when a player killed the mob. A mob with the effect from elsewhere
	 * always triggers it.
	 */
	public static boolean innateEffectTriggers(LivingEntity entity, Holder<MobEffect> effect, boolean onDeath) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		if (data == null) {
			return true;
		}
		for (String id : data.modifiers()) {
			if (effect.equals(INNATE_EFFECTS.get(id))) {
				if (onDeath && !killedByPlayer(entity)) {
					return false;
				}
				return entity.getRandom().nextDouble() < value(entity, id);
			}
		}
		return true;
	}

	/**
	 * Whether a player killed the entity, as vanilla counts it for drops and XP: the player, their projectile or their
	 * wolf hit it within the last 5 seconds. Sunlight, falls, lava and other mobs on their own don't count.
	 */
	public static boolean killedByPlayer(LivingEntity entity) {
		return entity.getLastHurtByPlayer() != null;
	}

	/** Sunproof mobs take less burning damage, and at 100% don't catch fire in daylight at all. */
	public static float sunproof(float amount, LivingEntity victim, DamageSource source) {
		return source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE) ? (float) (amount * (1 - Math.min(1, value(victim, "sunproof")))) : amount;
	}

	/** A Wither Skeleton with a bow: it rolls ranged modifiers, from its own column. */
	public static boolean isWitherArcher(Mob mob) {
		return mob.getType() == EntityTypes.WITHER_SKELETON && mob.getMainHandItem().is(Items.BOW);
	}

	/** A Skeleton with a sword: it fights like a zombie, so it rolls a zombie's modifiers. */
	public static boolean isSwordSkeleton(Mob mob) {
		return mob.getType() == EntityTypes.SKELETON && mob.getMainHandItem().is(ItemTags.SWORDS);
	}

	/** Whether the entity has the modifier. */
	public static boolean has(LivingEntity entity, String modifier) {
		MobData data = entity.getAttached(PrimordialData.MOB);
		return data != null && data.modifiers().contains(modifier);
	}

	/**
	 * Brutal: more damage from every hit the mob deals. Sharpshooter: more from its projectiles. Berserking: more the lower its
	 * health. Executing: more to players below half health. Marking: more to marked targets. A Summoner's copies deal half.
	 */
	public static float scaleDamage(float amount, LivingEntity victim, DamageSource source) {
		if (!(source.getEntity() instanceof Mob attacker)) {
			return amount;
		}
		double sharpshooter = source.getDirectEntity() instanceof Projectile ? value(attacker, "sharpshooter") : 0;
		double copy = attacker.entityTags().contains(MobBehaviours.COPY_TAG) ? MobBehaviours.COPY_STRENGTH : 1;
		double executing = victim instanceof Player && victim.getHealth() < victim.getMaxHealth() / 2 ? value(attacker, "executing") : 0;
		Mark mark = MARKS.get(victim);
		double marked = mark != null && mark.until() > victim.level().getGameTime() ? mark.bonus() : 0;
		return (float) (amount * (1 + value(attacker, "brutal")) * (1 + sharpshooter) * (1 + berserking(attacker)) * (1 + executing) * (1 + marked) * copy);
	}

	/** Berserking: the bonus grows evenly as health drops, up to the modifier's value. */
	private static double berserking(Mob mob) {
		return value(mob, "berserking") * (1 - mob.getHealth() / mob.getMaxHealth());
	}

	/** Once a second: Regenerating heals, Shielded refills 1 HP out of combat, then the behaviours. */
	public static void tick(Mob mob) {
		double regenerating = value(mob, "regenerating");
		if (regenerating > 0) {
			mob.heal((float) regenerating);
		}
		double shielded = value(mob, "shielded");
		if (shielded > 0 && mob.tickCount - mob.getLastHurtByMobTimestamp() > SHIELD_REFILL_AFTER_TICKS) {
			mob.setAbsorptionAmount((float) Math.min(shielded * mob.getMaxHealth(), mob.getAbsorptionAmount() + 1));
		}
		if (has(mob, "berserking") && mob.level() instanceof ServerLevel level) {
			for (Holder<Attribute> speed : List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED)) {
				AttributeInstance instance = mob.getAttribute(speed);
				if (instance != null) {
					instance.addOrUpdateTransientModifier(new AttributeModifier(Primordial.id("mob.berserking"), berserking(mob), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
				}
			}
			if (mob.getHealth() < mob.getMaxHealth() / 2) {
				level.sendParticles(ParticleTypes.ANGRY_VILLAGER, mob.getX(), mob.getY() + mob.getBbHeight(), mob.getZ(), 1, 0.3, 0.2, 0.3, 0);
			}
		}
		particles(mob);
		MobBehaviours.tick(mob);
		MobAbilities.tick(mob);
	}

	/** Once a second: the element's and the rarity's particles, none while invisible. */
	static void particles(Mob mob) {
		if (!mob.isInvisible()) {
			elementParticles(mob);
			rarityParticles(mob);
		}
	}

	private static void onHit(Mob attacker, LivingEntity victim, float damage) {
		MobData data = attacker.getAttached(PrimordialData.MOB);
		if (data == null) {
			return;
		}
		for (String id : data.modifiers()) {
			double value = value(attacker, id);
			Holder<MobEffect> effect = HIT_EFFECTS.get(id);
			if (effect != null) {
				victim.addEffect(new MobEffectInstance(effect, (int) Math.round(value * 20), EffectStrengths.likeVanilla(effect)), attacker);
			}
			switch (id) {
				case "vampiric" -> ItemEffects.vampiricHeal(attacker, victim, damage, value);
				// Hunger V: a husk's Hunger I would hardly show
				case "famishing" -> victim.addEffect(new MobEffectInstance(MobEffects.HUNGER, (int) Math.round(value * 20), 4), attacker);
				case "marking" -> {
					double seconds = PrimordialConfig.get().combat().markSeconds();
					MARKS.put(victim, new Mark(value, victim.level().getGameTime() + Math.round(seconds * 20)));
					victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) Math.round(seconds * 20)), attacker);
				}
				case "launching" -> {
					// the speed that reaches the height against gravity
					victim.push(0, Math.sqrt(0.18 * value) * (1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0);
					victim.syncVelocity = true;
					attacker.playSound(SoundEvents.IRON_GOLEM_ATTACK);
				}
				default -> {
				}
			}
		}
	}
}
