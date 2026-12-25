package obujekuto.primordial.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import obujekuto.primordial.core.data.HealthBeforeHit;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.mob.MobAttacks;
import obujekuto.primordial.world.WorldTweaks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.food.FoodProperties;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.temperature.BodyTemperature;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectCategory;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.rarity.ModifierDefinition;

/** The item modifiers that need code: on-hit effects, crits, blocking, block drops, pickup and fishing. */
public final class ItemEffects {
	/** On-hit modifiers that apply a vanilla effect for the rolled number of seconds. */
	private static final Map<String, Holder<MobEffect>> HIT_EFFECTS = Map.of(
			"crippling", MobEffects.SLOWNESS,
			"weakening", MobEffects.WEAKNESS);
	private static final int NIGHTSIGHT_TICKS = 260;
	/** Rallying starts below this share of max health, then waits out the cooldown. */
	private static final double RALLYING_BELOW = 0.3;
	private static final int RALLYING_COOLDOWN_TICKS = 60 * 20;
	/** Game time each entity last rallied. */
	private static final Map<UUID, Long> LAST_RALLY = new HashMap<>();
	/** Hunger points a Reaping kill restores. */
	private static final int REAPING_FOOD = 2;
	/** Game time of each entity's last Freezing hit, for the cooldown. */
	private static final Map<LivingEntity, Long> LAST_FROZEN = new WeakHashMap<>();
	/** The one target each attacker has marked. */
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	/** A Marking weapon's mark: who carries it, until which game time, and the share of extra damage it adds. */
	private record Mark(LivingEntity target, long until, double bonus) {
		boolean on(LivingEntity entity) {
			return target == entity && entity.level().getGameTime() < until;
		}
	}

	/** Vampiric healing per entity in the current second: [second, healed]. */
	private static final Map<UUID, double[]> VAMPIRIC_HEALED = new HashMap<>();

	/** Avenging: how long the stronger hit waits after a block, and the game time each blocker's runs out. */
	private static final int AVENGING_TICKS = 60;
	private static final Map<UUID, Long> AVENGING_UNTIL = new HashMap<>();

	private static final Identifier SUREFOOTED = Primordial.id("surefooted_grip");
	/** Friction of most blocks; ice has 0.98 and slime 0.8. */
	private static final float ORDINARY_FRICTION = 0.6f;
	private static final TagKey<DamageType> MELEE = TagKey.create(Registries.DAMAGE_TYPE, Primordial.id("melee"));
	/** What Beheading axes can take: the mobs whose head is an item. The dragon doesn't die like other mobs. */
	private static final Map<EntityType<?>, Item> HEADS = Map.of(EntityTypes.ZOMBIE, Items.ZOMBIE_HEAD, EntityTypes.SKELETON, Items.SKELETON_SKULL,
			EntityTypes.WITHER_SKELETON, Items.WITHER_SKELETON_SKULL, EntityTypes.CREEPER, Items.CREEPER_HEAD, EntityTypes.PIGLIN, Items.PIGLIN_HEAD);

	private ItemEffects() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			VAMPIRIC_HEALED.clear();
			LAST_RALLY.clear();
			MARKS.clear();
			AVENGING_UNTIL.clear();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 1200 == 0) {
				long second = server.overworld().getGameTime() / 20;
				VAMPIRIC_HEALED.values().removeIf(healed -> healed[0] < second - 1);
			}
			server.getPlayerList().getPlayers().forEach(ItemEffects::surefooted);
			if (server.getTickCount() % 2 == 0) {
				server.getPlayerList().getPlayers().forEach(ItemEffects::pullItems);
			}
			if (server.getTickCount() % 20 == 0) {
				server.getPlayerList().getPlayers().forEach(ItemEffects::nightsight);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register(ItemEffects::reaping);
		ServerLivingEntityEvents.AFTER_DEATH.register(ItemEffects::beheading);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (damageTaken > 0) {
				rallying(victim);
			}
			if (!(source.getEntity() instanceof LivingEntity attacker) || source.is(Elements.ELEMENT)) {
				return;
			}
			if (blocked && source.getDirectEntity() instanceof AbstractArrow arrow && attacker != victim && victim.level() instanceof ServerLevel level) {
				ItemStack shield = victim.getItemBlockingWith();
				if (shield != null && level.getRandom().nextDouble() < value(shield, "reflective")) {
					reflect(level, victim, arrow, attacker);
				}
			}
			if (blocked && source.getDirectEntity() == attacker && victim.level() instanceof ServerLevel level) {
				ItemStack shield = victim.getItemBlockingWith();
				double spiked = shield == null ? 0 : value(shield, "spiked");
				if (spiked > 0) {
					attacker.hurtServer(level, victim.damageSources().thorns(victim), (float) (baseDamage * spiked));
				}
				double parrying = shield == null ? 0 : value(shield, "parrying");
				if (parrying > 0) {
					attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) Math.round(parrying * 20)), victim);
				}
				double repelling = shield == null ? 0 : value(shield, "repelling");
				if (repelling > 0) {
					attacker.knockback(repelling, victim.getX() - attacker.getX(), victim.getZ() - attacker.getZ(), source, baseDamage);
					attacker.syncVelocity = true;
				}
				if (shield != null && level.getRandom().nextDouble() < value(shield, "stunning")) {
					Stun.apply(attacker);
				}
				if (shield != null && value(shield, "avenging") > 0) {
					AVENGING_UNTIL.put(victim.getUUID(), level.getGameTime() + AVENGING_TICKS);
				}
			}
			if (blocked || damageTaken <= 0) {
				return;
			}
			ItemStack weapon = weapon(source);
			if (weapon == null) {
				return;
			}
			double vampiric = value(weapon, "vampiric");
			if (vampiric > 0) {
				vampiricHeal(attacker, victim, damageTaken, vampiric);
			}
			hitEffects(attacker, victim, weapon);
		});
	}

	/** Crippling, Weakening and Marking, from a hit or a fishing hook. */
	private static void hitEffects(LivingEntity attacker, LivingEntity victim, ItemStack weapon) {
		for (var effect : HIT_EFFECTS.entrySet()) {
			double seconds = value(weapon, effect.getKey());
			if (seconds > 0) {
				victim.addEffect(new MobEffectInstance(effect.getValue(), (int) Math.round(seconds * 20)), attacker);
			}
		}
		double marking = value(weapon, "marking");
		if (marking > 0) {
			mark(attacker, victim, marking);
		}
	}

	/** What a fishing hook does to the target it catches: the rod's on-hit enchantments. */
	static void hooked(LivingEntity target, Player angler, ItemStack rod) {
		hitEffects(angler, target, rod);
		if (angler.getRandom().nextDouble() < value(rod, "stunning")) {
			Stun.apply(target);
		}
	}

	/** Avenging shields: the first melee hit within 3 s of a block deals more damage. */
	public static float avengingDamage(float amount, DamageSource source) {
		if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker) {
			return amount;
		}
		Long until = AVENGING_UNTIL.remove(attacker.getUUID());
		return until == null || until < attacker.level().getGameTime() ? amount
				: (float) (amount * (1 + Math.max(value(attacker.getMainHandItem(), "avenging"), value(attacker.getOffhandItem(), "avenging"))));
	}

	/**
	 * Vampiric, on items and mobs: heals a share of the damage the hit really did (never more than the victim had
	 * left), at most {@code vampiric_max_per_second} each second.
	 */
	public static void vampiricHeal(LivingEntity attacker, LivingEntity victim, float damageTaken, double share) {
		long second = attacker.level().getGameTime() / 20;
		double[] healed = VAMPIRIC_HEALED.computeIfAbsent(attacker.getUUID(), id -> new double[2]);
		if (healed[0] != second) {
			healed[0] = second;
			healed[1] = 0;
		}
		double amount = Math.min(HealthBeforeHit.dealt(victim, damageTaken) * share,
				PrimordialConfig.get().combat().vampiricMaxPerSecond() - healed[1]);
		if (amount > 0) {
			healed[1] += amount;
			attacker.heal((float) amount);
		}
	}

	/** Rallying chestplates: Regeneration II for the rank's seconds when health drops below 30%, then a cooldown. */
	private static void rallying(LivingEntity victim) {
		double seconds = value(victim.getItemBySlot(EquipmentSlot.CHEST), "rallying");
		long now = victim.level().getGameTime();
		if (seconds <= 0 || victim.getHealth() >= victim.getMaxHealth() * RALLYING_BELOW
				|| now - LAST_RALLY.getOrDefault(victim.getUUID(), Long.MIN_VALUE / 2) < RALLYING_COOLDOWN_TICKS) {
			return;
		}
		LAST_RALLY.put(victim.getUUID(), now);
		victim.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) Math.round(seconds * 20), 1));
	}

	/** Reflective shields send a blocked arrow back at its shooter: a new arrow that can't be picked up, the old one gone. */
	private static void reflect(ServerLevel level, LivingEntity victim, AbstractArrow arrow, LivingEntity shooter) {
		Arrow back = new Arrow(level, victim, new ItemStack(Items.ARROW), null);
		back.pickup = AbstractArrow.Pickup.DISALLOWED;
		Vec3 to = shooter.getEyePosition().subtract(back.position());
		back.shoot(to.x, to.y + to.horizontalDistance() * 0.1, to.z, (float) Math.max(1.6, arrow.getDeltaMovement().length()), 1);
		level.addFreshEntity(back);
		arrow.discard();
	}

	/**
	 * Reaping: a kill may restore hunger, by chance at the weapon's rank, less where area fatigue cuts kill XP.
	 */
	private static void reaping(LivingEntity victim, DamageSource source) {
		ItemStack weapon = source.getWeaponItem();
		if (!(source.getEntity() instanceof Player player) || weapon == null) {
			return;
		}
		double chance = value(weapon, "reaping") * obujekuto.primordial.loot.KillRules.fatigueMultiplier(victim);
		if (chance > 0 && player.getRandom().nextDouble() < chance) {
			player.getFoodData().eat(REAPING_FOOD, 0);
		}
	}

	/** Beheading: a player's kill may drop the mob's head, less often where area fatigue cuts drops. */
	private static void beheading(LivingEntity victim, DamageSource source) {
		Item head = HEADS.get(victim.getType());
		ItemStack weapon = source.getWeaponItem();
		if (head == null || weapon == null || !(source.getEntity() instanceof Player) || !(victim.level() instanceof ServerLevel level) || MobAttacks.isSummon(victim)) {
			return;
		}
		if (level.getRandom().nextDouble() < value(weapon, "beheading") * obujekuto.primordial.loot.KillRules.fatigueMultiplier(victim)) {
			victim.spawnAtLocation(level, new ItemStack(head));
		}
	}

	/** Hearty helmets: food gives more saturation. */
	public static FoodProperties hearty(FoodProperties food, Player player) {
		double hearty = value(player.getItemBySlot(EquipmentSlot.HEAD), "hearty");
		return hearty > 0 ? new FoodProperties(food.nutrition(), (float) (food.saturation() * (1 + hearty)), food.canAlwaysEat()) : food;
	}

	/** Sturdy shields are disabled for less time by axes and maces. */
	public static float sturdy(float seconds, ItemStack shield) {
		return (float) (seconds * (1 - value(shield, "sturdy")));
	}

	/** Nimble bows draw faster: the time held counts for more. */
	public static int nimble(int ticksHeld, ItemStack bow) {
		double nimble = value(bow, "nimble");
		return nimble > 0 ? (int) Math.round(ticksHeld / (1 - nimble)) : ticksHeld;
	}

	/** Keen: a fully charged melee hit may crit without jumping. */
	public static boolean keenCrit(Player player) {
		double keen = value(player.getMainHandItem(), "keen");
		return keen > 0 && player.getAttackStrengthScale(0.5f) > 0.9f && player.getRandom().nextDouble() < keen;
	}

	/** Savage: adds to the critical hit multiplier. */
	public static float critMultiplier(float multiplier, Player player) {
		return (float) (multiplier + value(player.getMainHandItem(), "savage"));
	}


	/** Smelting tools: drops may come out smelted, as a furnace would. */
	public static List<ItemStack> blockDrops(List<ItemStack> drops, ServerLevel level, Entity breaker, ItemStack tool) {
		if (tool == null || drops.isEmpty()) {
			return drops;
		}
		List<ItemStack> result = new ArrayList<>(drops);
		if (level.getRandom().nextDouble() < value(tool, "smelting")) {
			result.replaceAll(stack -> smelted(stack, level));
		}
		return result;
	}

	/**
	 * Gathering tools: a block mined with the right tool (one that digs it faster, or a hoe on a ripe crop) may put its
	 * drops straight into the inventory. What doesn't fit is left to drop.
	 */
	public static List<ItemStack> gathering(List<ItemStack> drops, ServerLevel level, BlockState state, Entity breaker, ItemStack tool) {
		if (breaker instanceof Player player && !drops.isEmpty() && level.getRandom().nextDouble() < value(tool, "gathering")
				&& (tool.getDestroySpeed(state) > 1 || tool.is(ItemTags.HOES) && WorldTweaks.replanted(state) != null)) {
			int before = drops.stream().mapToInt(ItemStack::getCount).sum();
			drops.forEach(player.getInventory()::add);
			if (drops.stream().mapToInt(ItemStack::getCount).sum() < before) {
				level.playSound(null, player, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2f, 1.5f);
			}
		}
		return drops;
	}

	/** The stack as a furnace would turn it out, or itself when it doesn't smelt. */
	static ItemStack smelted(ItemStack stack, ServerLevel level) {
		return level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level)
				.map(recipe -> recipe.value().assemble(new SingleRecipeInput(stack)))
				.map(smelted -> smelted.copyWithCount(smelted.getCount() * stack.getCount())).orElse(stack);
	}

	/** Magnetic: items within the radius of a worn Magnetic chestplate or elytra, or a held Magnetic tool, drift to the player. */
	static void pullItems(ServerPlayer player) {
		ItemStack held = player.getMainHandItem();
		double radius = Math.max(value(player.getItemBySlot(EquipmentSlot.CHEST), "magnetic"), held.has(DataComponents.TOOL) ? value(held, "magnetic") : 0);
		if (radius <= 0) {
			return;
		}
		Vec3 target = player.position().add(0, 0.5, 0);
		for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(radius), item -> !item.hasPickUpDelay())) {
			item.setDeltaMovement(target.subtract(item.position()).normalize().scale(0.35));
		}
	}

	/**
	 * Surefooted on ice and slime: brings slippery blocks closer to ordinary friction, all the way at a value of 1. The
	 * client moves the player, so this sets the synced friction attribute for the block underfoot. That attribute would
	 * make ordinary ground sticky, so it lets go as early as the player's ping needs before they step off.
	 */
	private static void surefooted(ServerPlayer player) {
		AttributeInstance friction = player.getAttribute(Attributes.FRICTION_MODIFIER);
		double value = value(player.getItemBySlot(EquipmentSlot.FEET), "surefooted");
		double grip = 0;
		if (value > 0) {
			BlockPos below = player.getBlockPosBelowThatAffectsMyMovement();
			Vec3 ahead = player.getKnownMovement().scale(2 + player.connection.latency() / 50.0);
			BlockState next = ground(player.level(), BlockPos.containing(player.getX() + ahead.x, below.getY(), player.getZ() + ahead.z));
			grip = grip(ground(player.level(), below), value);
			if (!next.isAir()) {
				grip = Math.min(grip, grip(next, value));
			}
		}
		AttributeModifier current = friction.getModifier(SUREFOOTED);
		if (grip == 0) {
			friction.removeModifier(SUREFOOTED);
		} else if (current == null || current.amount() != grip) {
			friction.addOrUpdateTransientModifier(new AttributeModifier(SUREFOOTED, grip, Operation.ADD_VALUE));
		}
	}

	/** The block at the position or up to two below it, so a jump keeps its grip. Air when there is none. */
	private static BlockState ground(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		for (int down = 1; down <= 2 && state.isAir(); down++) {
			state = level.getBlockState(pos.below(down));
		}
		return state;
	}

	/** What to add to the friction attribute to move the block's friction by the share towards ordinary ground's. */
	private static double grip(BlockState state, double share) {
		double slip = state.getBlock().getFriction();
		return slip <= ORDINARY_FRICTION ? 0 : (slip - ORDINARY_FRICTION) * share / (1 - slip);
	}

	/** Bountiful: a chance to get a catch or a crop harvest twice. */
	static void bountiful(List<ItemStack> items, ItemStack tool, RandomSource random) {
		if (random.nextDouble() < value(tool, "bountiful")) {
			List.copyOf(items).forEach(stack -> items.add(stack.copy()));
		}
	}

	/** Enriching: more XP, a fraction of a point as a chance of one more. */
	public static int enriching(int xp, ItemStack tool, RandomSource random) {
		double more = xp * value(tool, "enriching");
		return xp + (int) more + (random.nextDouble() < more - (int) more ? 1 : 0);
	}

	/** A modifier's value at its rank on a working item, or 0 when the item lacks it, it is turned off, or the item is Broken. */
	public static double value(ItemStack stack, String modifier) {
		if (stack.isEmpty() || stack.isBroken()) {
			return 0;
		}
		Identifier id = Primordial.id(modifier);
		for (var entry : stack.getEnchantments().entrySet()) {
			if (entry.getKey().is(id)) {
				var config = PrimordialConfig.get();
				ModifierDefinition definition = config.itemModifiers().getOrDefault(modifier, config.vanillaEnchants().get(modifier));
				return definition.enabled() ? definition.value(entry.getIntValue(), config.enchanting().maxRank()) : 0;
			}
		}
		return 0;
	}

	/** What a hit was dealt with: the weapon, or for a wolf's bite its armor, which carries the wolf's enchantments. */
	public static ItemStack weapon(DamageSource source) {
		return source.getDirectEntity() instanceof Wolf wolf && source.getEntity() == wolf ? wolf.getBodyArmorItem() : source.getWeaponItem();
	}

	/** The summed value of an enchantment on worn armor, a wolf's included. */
	static double worn(LivingEntity entity, String modifier) {
		double sum = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.isArmor()) {
				sum += value(entity.getItemBySlot(slot), modifier);
			}
		}
		return sum;
	}

	/** The share a protection takes off, from 0 to the resistance cap. */
	private static double protection(LivingEntity victim, String modifier) {
		return Math.min(worn(victim, modifier), PrimordialConfig.get().combat().resistanceCap());
	}

	/** Melee Protection: less damage from melee hits, after armor. Projectile and Blast Protection do theirs the vanilla way. */
	public static float meleeProtection(float damage, LivingEntity victim, DamageSource source) {
		return source.is(MELEE) ? (float) (damage * (1 - protection(victim, "melee_protection"))) : damage;
	}

	/** Melee and Projectile Protection take the same share off the hit's knockback as off its damage. */
	public static double protectedKnockback(double power, LivingEntity victim, DamageSource source) {
		String modifier = source.is(MELEE) ? "melee_protection" : source.is(DamageTypeTags.IS_PROJECTILE) ? "projectile_protection" : null;
		return modifier == null ? power : power * (1 - protection(victim, modifier));
	}

	/** Executing: more damage to targets below 30% health. */
	public static float executeDamage(float amount, LivingEntity victim, DamageSource source) {
		ItemStack weapon = weapon(source);
		if (weapon == null || victim.getHealth() >= victim.getMaxHealth() * 0.3f) {
			return amount;
		}
		return (float) (amount * (1 + value(weapon, "executing")));
	}

	/** Marking: moves the attacker's mark to this target, or starts its time over. */
	private static void mark(LivingEntity attacker, LivingEntity victim, double bonus) {
		long ticks = Math.round(PrimordialConfig.get().combat().markSeconds() * 20);
		Mark old = MARKS.put(attacker.getUUID(), new Mark(victim, victim.level().getGameTime() + ticks, bonus));
		if (old != null && old.target != victim && old.on(old.target) && MARKS.values().stream().noneMatch(mark -> mark.on(old.target))) {
			old.target.removeEffect(MobEffects.GLOWING);
		}
		victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) ticks), attacker);
	}

	/** A marked target takes more damage from everything; of several players' marks the strongest counts. */
	public static float markedDamage(float amount, LivingEntity victim) {
		double bonus = MARKS.values().stream().filter(mark -> mark.on(victim)).mapToDouble(Mark::bonus).max().orElse(0);
		// /kill deals the highest float there is
		return (float) Math.min(Float.MAX_VALUE, amount * (1 + bonus));
	}

	/** Resilient: harmful effects are shorter by the summed value of the worn pieces, up to the resistance cap. */
	public static MobEffectInstance resilient(MobEffectInstance effect, LivingEntity target) {
		if (effect.isInfiniteDuration() || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
			return effect;
		}
		double shorter = protection(target, "resilient");
		if (shorter <= 0) {
			return effect;
		}
		int duration = Math.max(1, (int) Math.round(effect.getDuration() * (1 - shorter)));
		return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
	}

	/**
	 * Nightsight helmets give Night Vision where the light is at or below the rank's level, for longer than the 10 s
	 * where the screen starts flickering, and take it away again in brighter light.
	 */
	static void nightsight(ServerPlayer player) {
		double light = value(player.getItemBySlot(EquipmentSlot.HEAD), "nightsight");
		boolean dark = light > 0 && player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())) <= light;
		MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
		if (dark) {
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHTSIGHT_TICKS, 0, true, false, true));
		} else if (current != null && current.isAmbient() && !current.isVisible() && current.getDuration() <= NIGHTSIGHT_TICKS) {
			player.removeEffect(MobEffects.NIGHT_VISION);
		}
	}

	/** Applies the Freezing effect from a hit, unless the victim was frozen by a hit within the cooldown. */
	public static void freezingHit(LivingEntity victim) {
		var config = PrimordialConfig.get().temperature();
		long now = victim.level().getGameTime();
		Long last = LAST_FROZEN.get(victim);
		if (last != null && now - last < config.freezingHitCooldown() * 20L) {
			return;
		}
		LAST_FROZEN.put(victim, now);
		int ticks = BodyTemperature.freezingHit(victim, config.freezingHitSeconds() * 20);
		if (ticks > 0) {
			victim.addEffect(new MobEffectInstance(MobEffects.FREEZING, ticks));
		}
	}
}
