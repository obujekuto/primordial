package obujekuto.primordial.item;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.mixin.enchanting.DataComponentMapBuilderAccessor;
import obujekuto.primordial.rarity.ModifierDefinition;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ConditionalEffect;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.AddValue;
import net.minecraft.world.item.enchantment.effects.EnchantmentAttributeEffect;
import net.minecraft.world.item.enchantment.effects.MultiplyValue;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.mixin.enchanting.EnchantmentBuilderAccessor;

/**
 * Vanilla enchantments ranked I–X by the Vanilla enchants sheet (vanilla_enchants.json): every value an enchantment's
 * effects compute from its level is replaced by one that follows the sheet's Rank I to Rank X, scaled the way vanilla's
 * own top level relates to the sheet's value at that level. Multishot, Flame, Infinity, Channeling, Silk Touch's
 * drops and the extra levels of Fortune, Looting and Luck of the Sea are handled in code; Quick Charge and Silk Touch's
 * block XP follow tables.
 */
public final class VanillaRanks {
	/**
	 * What each vanilla enchantment does at its own top level, in the sheet's unit: Sharpness V is +3 damage. Every
	 * value of the enchantment is scaled by the sheet's value over this one, so its other effects (Bane's slowness,
	 * Lunge's hunger cost) grow along.
	 */
	private static final Map<ResourceKey<Enchantment>, Double> VANILLA_TOP_VALUE = Map.ofEntries(
			Map.entry(Enchantments.PROTECTION, 0.16), Map.entry(Enchantments.BLAST_PROTECTION, 0.32),
			Map.entry(Enchantments.PROJECTILE_PROTECTION, 0.32), Map.entry(Enchantments.FEATHER_FALLING, 0.48),
			Map.entry(Enchantments.THORNS, 0.45), Map.entry(Enchantments.RESPIRATION, 45.0), Map.entry(Enchantments.DEPTH_STRIDER, 1.0),
			Map.entry(Enchantments.FROST_WALKER, 4.0), Map.entry(Enchantments.SOUL_SPEED, 0.4), Map.entry(Enchantments.SWIFT_SNEAK, 0.45),
			Map.entry(Enchantments.SHARPNESS, 3.0), Map.entry(Enchantments.SMITE, 12.5), Map.entry(Enchantments.BANE_OF_ARTHROPODS, 12.5),
			Map.entry(Enchantments.KNOCKBACK, 2.0), Map.entry(Enchantments.FIRE_ASPECT, 8.0), Map.entry(Enchantments.LOOTING, 3.0),
			Map.entry(Enchantments.SWEEPING_EDGE, 0.75), Map.entry(Enchantments.LUNGE, 3.0), Map.entry(Enchantments.DENSITY, 2.5),
			Map.entry(Enchantments.BREACH, 0.6), Map.entry(Enchantments.WIND_BURST, 16.0), Map.entry(Enchantments.IMPALING, 12.5),
			Map.entry(Enchantments.LOYALTY, 3.0), Map.entry(Enchantments.RIPTIDE, 3.0), Map.entry(Enchantments.POWER, 1.5),
			Map.entry(Enchantments.PUNCH, 2.0), Map.entry(Enchantments.PIERCING, 4.0), Map.entry(Enchantments.EFFICIENCY, 26.0),
			Map.entry(Enchantments.LUCK_OF_THE_SEA, 3.0), Map.entry(Enchantments.LURE, 15.0), Map.entry(Enchantments.MENDING, 2.0));
	/** Enchantments whose rank is a level plus a chance of one more: 0.3 Fortune per rank, so Fortune V is II and a 50% chance of III. */
	private static final Set<ResourceKey<Enchantment>> FRACTIONAL = Set.of(Enchantments.FORTUNE, Enchantments.LOOTING, Enchantments.LUCK_OF_THE_SEA);
	/** Multishot: at most two extra arrows, in a cluster this many degrees wide, each dealing this share of the damage. */
	private static final int MULTISHOT_MAX_EXTRA = 2;
	private static final float MULTISHOT_SPREAD = 1.5f;
	private static final double MULTISHOT_DAMAGE = 0.5;
	/** Tag of Multishot's extra arrows: they hit through the target's hurt cooldown. */
	public static final String MULTISHOT_TAG = "primordial.multishot";
	/**
	 * Quick Charge's change to the 1.25 s crossbow charge by rank: vanilla's steps up to III, then smaller ones down to
	 * 0.2 s at X. Vanilla's own step at V would load instantly, and past V never.
	 */
	static final List<Float> QUICK_CHARGE = List.of(-0.25f, -0.5f, -0.75f, -0.8f, -0.85f, -0.9f, -0.94f, -0.98f, -1.02f, -1.05f);
	/** Share of a block's XP kept by Silk Touch by rank: none up to V, all at X. */
	private static final List<Float> SILK_TOUCH_XP = List.of(0f, 0f, 0f, 0f, 0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f);
	/** Silk Touch below this rank works by chance, a fifth per rank. */
	private static final int SILK_TOUCH_SURE = 5;

	private VanillaRanks() {
	}

	/** Replaces the enchantment's level-based values with the sheet's ranks. */
	static void rankEffects(ResourceKey<Enchantment> key, Enchantment.Builder builder, EnchantmentBuilderAccessor accessor, ModifierDefinition ranks,
			int vanillaTop) {
		int maxRank = PrimordialConfig.get().enchanting().maxRank();
		float step = (float) ((ranks.max() - ranks.min()) / Math.max(1, maxRank - 1));
		if (key.equals(Enchantments.AQUA_AFFINITY)) {
			// underwater mining runs at 0.2 × (1 + amount) of the land speed, so the amount is 5 × the sheet's share − 1
			accessor.primordial$effects(EnchantmentEffectComponents.ATTRIBUTES).clear();
			builder.withEffect(EnchantmentEffectComponents.ATTRIBUTES, new EnchantmentAttributeEffect(Identifier.withDefaultNamespace("enchantment.aqua_affinity"),
					Attributes.SUBMERGED_MINING_SPEED, LevelBasedValue.perLevel((float) (ranks.min() * 5 - 1), step * 5), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (key.equals(Enchantments.UNBREAKING)) {
			// one chance for armor and tools alike
			rescale(accessor, value -> LevelBasedValue.perLevel((float) ranks.min(), step), true);
		} else if (key.equals(Enchantments.MULTISHOT)) {
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_COUNT).clear();
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_SPREAD).clear();
			builder.withEffect(EnchantmentEffectComponents.PROJECTILE_SPREAD, new AddValue(LevelBasedValue.constant(MULTISHOT_SPREAD)));
		} else if (key.equals(Enchantments.SILK_TOUCH)) {
			accessor.primordial$effects(EnchantmentEffectComponents.BLOCK_EXPERIENCE).clear();
			builder.withEffect(EnchantmentEffectComponents.BLOCK_EXPERIENCE, new MultiplyValue(LevelBasedValue.lookup(SILK_TOUCH_XP, LevelBasedValue.constant(1))));
		} else if (key.equals(Enchantments.CHANNELING)) {
			accessor.primordial$effects(EnchantmentEffectComponents.POST_ATTACK).clear();
			accessor.primordial$effects(EnchantmentEffectComponents.HIT_BLOCK).clear();
		} else if (VANILLA_TOP_VALUE.containsKey(key)) {
			double top = VANILLA_TOP_VALUE.get(key);
			// a one-level enchantment's values are constants, and still its level's
			rescale(accessor, value -> {
				float factor = (float) (value.calculate(vanillaTop) / top);
				return LevelBasedValue.perLevel((float) ranks.min() * factor, step * factor);
			}, vanillaTop == 1);
		}
	}

	/** Replaces every level-based value in the enchantment's effects, constants only with {@code constantsToo}. */
	@SuppressWarnings("unchecked")
	private static void rescale(EnchantmentBuilderAccessor accessor, UnaryOperator<LevelBasedValue> rank, boolean constantsToo) {
		UnaryOperator<LevelBasedValue> replace = value -> !constantsToo && value instanceof LevelBasedValue.Constant ? value : rank.apply(value);
		accessor.primordial$effectLists().values().forEach(list -> ((List<Object>) list).replaceAll(effect -> rewrite(effect, replace)));
		// the builder's map holds the same lists, so only its single effects are left to rewrite
		((DataComponentMapBuilderAccessor) accessor.primordial$effectMap()).primordial$map()
				.replaceAll((type, effect) -> effect instanceof List<?> ? effect : rewrite(effect, replace));
	}

	/**
	 * A copy of an effect with its level-based values replaced: records are rebuilt through their components, lists,
	 * optionals and direct holders looked into, anything else kept as it is.
	 */
	private static Object rewrite(Object value, UnaryOperator<LevelBasedValue> replace) {
		if (value instanceof LevelBasedValue levelBased) {
			return replace.apply(levelBased);
		}
		if (value instanceof List<?> list) {
			List<Object> copy = list.stream().map(element -> rewrite(element, replace)).toList();
			return copy.equals(list) ? list : copy;
		}
		if (value instanceof Optional<?> optional) {
			return optional.map(inner -> rewrite(inner, replace));
		}
		if (value instanceof Holder.Direct<?> direct) {
			Object inner = rewrite(direct.value(), replace);
			return inner == direct.value() ? direct : Holder.direct(inner);
		}
		if (!(value instanceof Record record)) {
			return value;
		}
		try {
			RecordComponent[] components = record.getClass().getRecordComponents();
			Object[] values = new Object[components.length];
			boolean changed = false;
			for (int i = 0; i < components.length; i++) {
				Method accessor = components[i].getAccessor();
				accessor.setAccessible(true);
				Object old = accessor.invoke(record);
				values[i] = rewrite(old, replace);
				changed |= values[i] != old;
			}
			if (!changed) {
				return record;
			}
			Constructor<?> constructor = record.getClass().getDeclaredConstructor(Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new));
			constructor.setAccessible(true);
			return constructor.newInstance(values);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Can't rank the enchantment effect " + record, e);
		}
	}

	/** The rank's value from vanilla_enchants.json. */
	private static double value(ResourceKey<Enchantment> key, int rank) {
		var config = PrimordialConfig.get();
		return config.vanillaEnchants().get(key.identifier().getPath()).value(rank, config.enchanting().maxRank());
	}

	/** Fortune, Looting and Luck of the Sea: the rank's value as a level, its fraction a chance of the next one. Others keep their level. */
	public static int rolledLevel(Holder<Enchantment> enchantment, int level, RandomSource random) {
		var key = enchantment.unwrapKey().orElse(null);
		if (level <= 0 || key == null || !FRACTIONAL.contains(key)) {
			return level;
		}
		double value = value(key, level);
		int whole = (int) Math.floor(value);
		return whole + (random.nextDouble() < value - whole ? 1 : 0);
	}

	/** Luck of the Sea: the rank's luck as a level and a chance of one more. */
	public static int fishingLuck(int luck, ItemStack rod, RandomSource random) {
		int rank = rank(rod, Enchantments.LUCK_OF_THE_SEA);
		return rank == 0 ? luck : luck - (int) value(Enchantments.LUCK_OF_THE_SEA, rank)
				+ rolledLevel(rod.getEnchantments().keySet().stream().filter(e -> e.is(Enchantments.LUCK_OF_THE_SEA)).findFirst().orElseThrow(), rank, random);
	}

	/** Multishot's extra arrows: one per full 100%, the rest a chance of one more, at most two. */
	public static int multishotExtra(ItemStack weapon, RandomSource random) {
		int multishot = rank(weapon, Enchantments.MULTISHOT);
		if (multishot == 0) {
			return 0;
		}
		double value = value(Enchantments.MULTISHOT, multishot);
		int extra = (int) Math.floor(value) + (random.nextDouble() < value - Math.floor(value) ? 1 : 0);
		return Math.min(MULTISHOT_MAX_EXTRA, extra);
	}

	/** An extra Multishot arrow: half damage, and it hits through the cooldown the first arrow left. */
	public static void multishotArrow(AbstractArrow arrow, double baseDamage) {
		arrow.addTag(MULTISHOT_TAG);
		arrow.setBaseDamage(baseDamage * MULTISHOT_DAMAGE);
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (source.getDirectEntity() instanceof ThrownTrident trident && !source.is(Elements.ELEMENT) && victim.level() instanceof ServerLevel level
					&& level.canSeeSky(victim.blockPosition())) {
				channel(level, trident, victim.blockPosition());
			}
		});
	}

	/** The rank of a vanilla enchantment on the item, or 0. */
	private static int rank(ItemStack stack, ResourceKey<Enchantment> key) {
		if (stack == null) {
			return 0;
		}
		for (var entry : stack.getEnchantments().entrySet()) {
			if (entry.getKey().is(key)) {
				return entry.getIntValue();
			}
		}
		return 0;
	}

	/** Flame: a burning arrow sets its target alight for the rank's seconds. */
	public static float flameSeconds(AbstractArrow arrow, float seconds) {
		int flame = rank(arrow.getWeaponItem(), Enchantments.FLAME);
		return flame > 0 ? (float) value(Enchantments.FLAME, flame) : seconds;
	}

	/**
	 * Infinity: the rank's value is the chance plain arrows are saved (always from V); past 100%, the rest is the
	 * chance tipped and spectral arrows are saved too, always at X. {@code used} is vanilla's count, {@code count} the
	 * count before enchantments.
	 */
	public static int ammoUse(ItemStack weapon, ItemStack ammo, int count, int used) {
		int infinity = rank(weapon, Enchantments.INFINITY);
		if (infinity == 0) {
			return used;
		}
		double chance = value(Enchantments.INFINITY, infinity);
		double roll = ThreadLocalRandom.current().nextDouble();
		if (ammo.is(Items.ARROW)) {
			return roll < chance ? used : count;
		}
		return roll < chance - 1 ? 0 : used;
	}

	/** Silk Touch below V works by chance, a fifth per rank; when it doesn't, blocks drop as if broken without it. */
	public static ItemStack silkTouchTool(ItemStack tool) {
		int silk = rank(tool, Enchantments.SILK_TOUCH);
		if (silk == 0 || silk >= SILK_TOUCH_SURE || ThreadLocalRandom.current().nextDouble() < silk / (double) SILK_TOUCH_SURE) {
			return tool;
		}
		ItemStack without = tool.copy();
		net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(without, enchantments -> enchantments.removeIf(e -> e.is(Enchantments.SILK_TOUCH)));
		return without;
	}

	/** A Channeling trident hitting a lightning rod under the open sky. */
	public static void tridentHitBlock(ThrownTrident trident, BlockPos pos) {
		if (trident.level() instanceof ServerLevel level && level.getBlockState(pos).is(BlockTags.LIGHTNING_RODS) && level.canSeeSky(pos.above())) {
			channel(level, trident, pos.above());
		}
	}

	/**
	 * Channeling calls lightning: in a thunderstorm with the rank's value as the chance, always from V; past 100%, the
	 * rest is the chance in rain.
	 */
	private static void channel(ServerLevel level, ThrownTrident trident, BlockPos pos) {
		int channeling = rank(trident.getWeaponItem(), Enchantments.CHANNELING);
		if (channeling == 0) {
			return;
		}
		double value = value(Enchantments.CHANNELING, channeling);
		double chance = level.isThundering() ? value : level.isRainingAt(pos) ? value - 1 : 0;
		if (ThreadLocalRandom.current().nextDouble() >= chance) {
			return;
		}
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		bolt.snapTo(Vec3.atBottomCenterOf(pos));
		if (trident.getOwner() instanceof ServerPlayer player) {
			bolt.setCause(player);
		}
		level.addFreshEntity(bolt);
		level.playSound(null, pos, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.WEATHER, 5, 1);
	}
}
