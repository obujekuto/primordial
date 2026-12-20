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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.temperature.BodyTemperature;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectCategory;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.rarity.ModifierDefinition;

/** The item modifiers that need code: on-hit effects, crits, blocking, block drops, pickup and fishing. */
public final class ItemEffects {
	/** On-hit modifiers that apply a vanilla effect for the rolled number of seconds. */
	private static final Map<String, Holder<MobEffect>> HIT_EFFECTS = Map.of(
			"crippling", MobEffects.SLOWNESS,
			"weakening", MobEffects.WEAKNESS);
	private static final int NIGHTSIGHT_TICKS = 260;
	/** Game time of each entity's last Freezing hit, for the cooldown. */
	private static final Map<LivingEntity, Long> LAST_FROZEN = new WeakHashMap<>();
	/** Vampiric healing per entity in the current second: [second, healed]. */
	private static final Map<UUID, double[]> VAMPIRIC_HEALED = new HashMap<>();

	private ItemEffects() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> VAMPIRIC_HEALED.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 1200 == 0) {
				long second = server.overworld().getGameTime() / 20;
				VAMPIRIC_HEALED.values().removeIf(healed -> healed[0] < second - 1);
			}
			if (server.getTickCount() % 2 == 0) {
				server.getPlayerList().getPlayers().forEach(ItemEffects::pullItems);
			}
			if (server.getTickCount() % 20 == 0) {
				server.getPlayerList().getPlayers().forEach(ItemEffects::nightsight);
			}
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (!(source.getEntity() instanceof LivingEntity attacker) || source.is(Elements.ELEMENT)) {
				return;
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
			for (var effect : HIT_EFFECTS.entrySet()) {
				double seconds = value(weapon, effect.getKey());
				if (seconds > 0) {
					victim.addEffect(new MobEffectInstance(effect.getValue(), (int) Math.round(seconds * 20)), attacker);
				}
			}
		});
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
			result.replaceAll(stack -> level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level)
					.map(recipe -> recipe.value().assemble(new SingleRecipeInput(stack)))
					.map(smelted -> smelted.copyWithCount(smelted.getCount() * stack.getCount())).orElse(stack));
		}
		return result;
	}

	/** Magnetic: items within the radius of any held or worn Magnetic item drift to the player. */
	static void pullItems(ServerPlayer player) {
		double radius = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			radius = Math.max(radius, value(player.getItemBySlot(slot), "magnetic"));
		}
		if (radius <= 0) {
			return;
		}
		Vec3 target = player.position().add(0, 0.5, 0);
		for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(radius), item -> !item.hasPickUpDelay())) {
			item.setDeltaMovement(target.subtract(item.position()).normalize().scale(0.35));
		}
	}

	/** Bountiful: a chance to catch everything twice. */
	public static void extraCatch(List<ItemStack> catches, ItemStack rod, RandomSource random) {
		if (random.nextDouble() < value(rod, "bountiful")) {
			List.copyOf(catches).forEach(stack -> catches.add(stack.copy()));
		}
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
				ModifierDefinition definition = config.itemModifiers().get(modifier);
				return definition.enabled() ? definition.value(entry.getIntValue(), config.enchanting().maxRank()) : 0;
			}
		}
		return 0;
	}

	/** What a hit was dealt with: the weapon, or for a wolf's bite its armor, which carries the wolf's enchantments. */
	public static ItemStack weapon(DamageSource source) {
		return source.getDirectEntity() instanceof Wolf wolf && source.getEntity() == wolf ? wolf.getBodyArmorItem() : source.getWeaponItem();
	}

	/** Savage on wolf armor: a stronger bite. */
	public static float wolfBite(float amount, DamageSource source) {
		return source.getDirectEntity() instanceof Wolf wolf && source.getEntity() == wolf
				? (float) (amount * (1 + value(wolf.getBodyArmorItem(), "savage"))) : amount;
	}

	/** Executing: more damage to targets below 30% health. */
	public static float executeDamage(float amount, LivingEntity victim, DamageSource source) {
		ItemStack weapon = source.getWeaponItem();
		if (weapon == null || victim.getHealth() >= victim.getMaxHealth() * 0.3f) {
			return amount;
		}
		return (float) (amount * (1 + value(weapon, "executing")));
	}

	/** Resilient: harmful effects on the wearer are shorter by the summed value of its worn pieces. */
	public static MobEffectInstance resilient(MobEffectInstance effect, LivingEntity target) {
		if (effect.isInfiniteDuration() || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
			return effect;
		}
		double shorter = 0;
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot.isArmor()) {
				shorter += value(target.getItemBySlot(slot), "resilient");
			}
		}
		if (shorter <= 0) {
			return effect;
		}
		int duration = Math.max(1, (int) Math.round(effect.getDuration() * Math.max(0, 1 - shorter)));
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
