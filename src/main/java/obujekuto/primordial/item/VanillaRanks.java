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
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import obujekuto.primordial.Primordial;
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
 * Primordial's copies of vanilla enchantments (primordial:sharpness, ...), ranked I–X by the Vanilla enchants sheet
 * (vanilla_enchants.json): every value a copy's effects compute from its level is replaced by one that follows the
 * sheet's Rank I to Rank X, scaled the way vanilla's own top level relates to the sheet's value at that level.
 * Multishot, Flame, Infinity, Channeling, Silk Touch's drops and the extra levels of Fortune, Looting and Luck of the Sea
 * are handled in code; Quick Charge and Silk Touch's block XP follow tables. Vanilla's own enchantments stay as they
 * are: items that have them get the copies instead ({@link #convert}), and vanilla code that asks for a vanilla
 * enchantment's level (loot tables' Fortune and Looting, Silk Touch checks) gets the copy's rank.
 */
public final class VanillaRanks {
	public static final ResourceKey<Enchantment> PROTECTION = copy("protection");
	public static final ResourceKey<Enchantment> BLAST_PROTECTION = copy("blast_protection");
	public static final ResourceKey<Enchantment> PROJECTILE_PROTECTION = copy("projectile_protection");
	public static final ResourceKey<Enchantment> FEATHER_FALLING = copy("feather_falling");
	public static final ResourceKey<Enchantment> THORNS = copy("thorns");
	public static final ResourceKey<Enchantment> RESPIRATION = copy("respiration");
	public static final ResourceKey<Enchantment> AQUA_AFFINITY = copy("aqua_affinity");
	public static final ResourceKey<Enchantment> DEPTH_STRIDER = copy("depth_strider");
	public static final ResourceKey<Enchantment> FROST_WALKER = copy("frost_walker");
	public static final ResourceKey<Enchantment> SOUL_SPEED = copy("soul_speed");
	public static final ResourceKey<Enchantment> SWIFT_SNEAK = copy("swift_sneak");
	public static final ResourceKey<Enchantment> SHARPNESS = copy("sharpness");
	public static final ResourceKey<Enchantment> SMITE = copy("smite");
	public static final ResourceKey<Enchantment> BANE_OF_ARTHROPODS = copy("bane_of_arthropods");
	public static final ResourceKey<Enchantment> KNOCKBACK = copy("knockback");
	public static final ResourceKey<Enchantment> FIRE_ASPECT = copy("fire_aspect");
	public static final ResourceKey<Enchantment> LOOTING = copy("looting");
	public static final ResourceKey<Enchantment> SWEEPING_EDGE = copy("sweeping_edge");
	public static final ResourceKey<Enchantment> LUNGE = copy("lunge");
	public static final ResourceKey<Enchantment> DENSITY = copy("density");
	public static final ResourceKey<Enchantment> BREACH = copy("breach");
	public static final ResourceKey<Enchantment> WIND_BURST = copy("wind_burst");
	public static final ResourceKey<Enchantment> IMPALING = copy("impaling");
	public static final ResourceKey<Enchantment> LOYALTY = copy("loyalty");
	public static final ResourceKey<Enchantment> RIPTIDE = copy("riptide");
	public static final ResourceKey<Enchantment> CHANNELING = copy("channeling");
	public static final ResourceKey<Enchantment> POWER = copy("power");
	public static final ResourceKey<Enchantment> PUNCH = copy("punch");
	public static final ResourceKey<Enchantment> FLAME = copy("flame");
	public static final ResourceKey<Enchantment> INFINITY = copy("infinity");
	public static final ResourceKey<Enchantment> MULTISHOT = copy("multishot");
	public static final ResourceKey<Enchantment> QUICK_CHARGE = copy("quick_charge");
	public static final ResourceKey<Enchantment> PIERCING = copy("piercing");
	public static final ResourceKey<Enchantment> EFFICIENCY = copy("efficiency");
	public static final ResourceKey<Enchantment> FORTUNE = copy("fortune");
	public static final ResourceKey<Enchantment> SILK_TOUCH = copy("silk_touch");
	public static final ResourceKey<Enchantment> LUCK_OF_THE_SEA = copy("luck_of_the_sea");
	public static final ResourceKey<Enchantment> LURE = copy("lure");
	public static final ResourceKey<Enchantment> UNBREAKING = copy("unbreaking");
	public static final ResourceKey<Enchantment> MENDING = copy("mending");
	/** Primordial's own Fire Protection, which vanilla Fire Protection becomes. */
	public static final ResourceKey<Enchantment> FIRE_PROTECTION = copy("fire_protection");

	/**
	 * What each vanilla enchantment does at its own top level, in the sheet's unit: Sharpness V is +3 damage. Every
	 * value of the enchantment is scaled by the sheet's value over this one, so its other effects (Bane's slowness,
	 * Lunge's hunger cost) grow along.
	 */
	private static final Map<ResourceKey<Enchantment>, Double> VANILLA_TOP_VALUE = Map.ofEntries(
			Map.entry(PROTECTION, 0.16), Map.entry(BLAST_PROTECTION, 0.32),
			Map.entry(PROJECTILE_PROTECTION, 0.32), Map.entry(FEATHER_FALLING, 0.48),
			Map.entry(THORNS, 0.45), Map.entry(RESPIRATION, 45.0), Map.entry(DEPTH_STRIDER, 1.0),
			Map.entry(FROST_WALKER, 4.0), Map.entry(SOUL_SPEED, 0.4), Map.entry(SWIFT_SNEAK, 0.45),
			Map.entry(SHARPNESS, 3.0), Map.entry(SMITE, 12.5), Map.entry(BANE_OF_ARTHROPODS, 12.5),
			Map.entry(KNOCKBACK, 2.0), Map.entry(FIRE_ASPECT, 8.0), Map.entry(LOOTING, 3.0),
			Map.entry(SWEEPING_EDGE, 0.75), Map.entry(LUNGE, 3.0), Map.entry(DENSITY, 2.5),
			Map.entry(BREACH, 0.6), Map.entry(WIND_BURST, 16.0), Map.entry(IMPALING, 12.5),
			Map.entry(LOYALTY, 3.0), Map.entry(RIPTIDE, 3.0), Map.entry(POWER, 1.5),
			Map.entry(PUNCH, 2.0), Map.entry(PIERCING, 4.0), Map.entry(EFFICIENCY, 26.0),
			Map.entry(LUCK_OF_THE_SEA, 3.0), Map.entry(LURE, 15.0), Map.entry(MENDING, 2.0));
	/** Enchantments whose rank is a level plus a chance of one more: 0.3 Fortune per rank, so Fortune V is II and a 50% chance of III. */
	private static final Set<ResourceKey<Enchantment>> FRACTIONAL = Set.of(FORTUNE, LOOTING, LUCK_OF_THE_SEA);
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
	static final List<Float> QUICK_CHARGE_STEPS = List.of(-0.25f, -0.5f, -0.75f, -0.8f, -0.85f, -0.9f, -0.94f, -0.98f, -1.02f, -1.05f);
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
		if (key.equals(AQUA_AFFINITY)) {
			// underwater mining runs at 0.2 × (1 + amount) of the land speed, so the amount is 5 × the sheet's share − 1
			accessor.primordial$effects(EnchantmentEffectComponents.ATTRIBUTES).clear();
			builder.withEffect(EnchantmentEffectComponents.ATTRIBUTES, new EnchantmentAttributeEffect(Primordial.id("enchantment.aqua_affinity"),
					Attributes.SUBMERGED_MINING_SPEED, LevelBasedValue.perLevel((float) (ranks.min() * 5 - 1), step * 5), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (key.equals(UNBREAKING)) {
			// one chance for armor and tools alike
			rescale(accessor, value -> LevelBasedValue.perLevel((float) ranks.min(), step), true);
		} else if (key.equals(MULTISHOT)) {
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_COUNT).clear();
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_SPREAD).clear();
			builder.withEffect(EnchantmentEffectComponents.PROJECTILE_SPREAD, new AddValue(LevelBasedValue.constant(MULTISHOT_SPREAD)));
		} else if (key.equals(SILK_TOUCH)) {
			accessor.primordial$effects(EnchantmentEffectComponents.BLOCK_EXPERIENCE).clear();
			builder.withEffect(EnchantmentEffectComponents.BLOCK_EXPERIENCE, new MultiplyValue(LevelBasedValue.lookup(SILK_TOUCH_XP, LevelBasedValue.constant(1))));
		} else if (key.equals(CHANNELING)) {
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

	private static ResourceKey<Enchantment> copy(String id) {
		return ResourceKey.create(Registries.ENCHANTMENT, Primordial.id(id));
	}

	/** The Primordial enchantment that replaces a vanilla one, or empty for those Primordial leaves alone (curses). */
	public static Optional<ResourceKey<Enchantment>> copyOf(ResourceKey<Enchantment> vanilla) {
		if (!vanilla.identifier().getNamespace().equals("minecraft")) {
			return Optional.empty();
		}
		String id = vanilla.identifier().getPath();
		return id.equals("fire_protection") || PrimordialConfig.get().vanillaEnchants().containsKey(id) ? Optional.of(copy(id)) : Optional.empty();
	}

	/**
	 * The rank of a vanilla enchantment's copy among the enchantments, or 0: vanilla code asking for the vanilla one
	 * (Fortune and Looting in loot tables, Silk Touch checks) gets the copy's.
	 */
	public static int copyRank(Holder<Enchantment> vanilla, ItemEnchantments enchantments) {
		ResourceKey<Enchantment> copy = vanilla.unwrapKey().flatMap(VanillaRanks::copyOf).orElse(null);
		if (copy == null) {
			return 0;
		}
		for (var entry : enchantments.entrySet()) {
			if (entry.getKey().is(copy)) {
				return entry.getIntValue();
			}
		}
		return 0;
	}

	/**
	 * Swaps the vanilla enchantments on a stack, or stored in a book, for Primordial's: each at the rank whose value is
	 * closest to what the vanilla level does (one-level enchantments at V), vanilla Fire Protection for Primordial's.
	 * True when anything changed.
	 */
	public static boolean convert(ItemStack stack, HolderGetter.Provider registries) {
		boolean changed = false;
		for (DataComponentType<ItemEnchantments> type : List.of(DataComponents.ENCHANTMENTS, DataComponents.STORED_ENCHANTMENTS)) {
			ItemEnchantments enchantments = stack.get(type);
			if (enchantments == null || enchantments.keySet().stream().noneMatch(e -> e.unwrapKey().flatMap(VanillaRanks::copyOf).isPresent())) {
				continue;
			}
			var lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
			ItemEnchantments.Mutable converted = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			for (var entry : enchantments.entrySet()) {
				Holder<Enchantment> vanilla = entry.getKey();
				var copy = vanilla.unwrapKey().flatMap(VanillaRanks::copyOf).flatMap(lookup::get);
				if (copy.isPresent()) {
					converted.upgrade(copy.get(), convertedRank(vanilla, entry.getIntValue()));
				} else {
					converted.upgrade(vanilla, entry.getIntValue());
				}
			}
			stack.set(type, converted.toImmutable());
			changed = true;
		}
		return changed;
	}

	/** The copy's rank whose value is closest to what the vanilla enchantment does at {@code level}. */
	static int convertedRank(Holder<Enchantment> vanilla, int level) {
		String id = vanilla.unwrapKey().orElseThrow().identifier().getPath();
		int top = vanilla.value().getMaxLevel();
		if (top == 1) {
			return 5;
		}
		if (id.equals("quick_charge")) {
			return Math.clamp(level, 1, QUICK_CHARGE_STEPS.size());
		}
		var config = PrimordialConfig.get();
		int maxRank = config.enchanting().maxRank();
		ModifierDefinition ranks = id.equals("fire_protection") ? config.itemModifiers().get(id) : config.vanillaEnchants().get(id);
		double target = switch (id) {
			case "fortune" -> level;
			// the chance a tool keeps its durability
			case "unbreaking" -> 1 - 1.0 / (level + 1);
			// 2 protection points, 8% less fire damage, per level
			case "fire_protection" -> 0.08 * level;
			default -> {
				double topValue = VANILLA_TOP_VALUE.getOrDefault(copy(id), (double) top);
				yield firstLevelBased(vanilla.value().effects())
						.map(value -> topValue * value.calculate(level) / value.calculate(top))
						.orElse(topValue * level / top);
			}
		};
		int best = 1;
		for (int rank = 2; rank <= ranks.ranks(maxRank); rank++) {
			if (Math.abs(ranks.value(rank, maxRank) - target) < Math.abs(ranks.value(best, maxRank) - target)) {
				best = rank;
			}
		}
		return best;
	}

	/** The first value in an enchantment's effects that changes with its level. */
	private static Optional<LevelBasedValue> firstLevelBased(Object value) {
		if (value instanceof LevelBasedValue levelBased) {
			return levelBased instanceof LevelBasedValue.Constant ? Optional.empty() : Optional.of(levelBased);
		}
		if (value instanceof net.minecraft.core.component.DataComponentMap map) {
			for (var component : map) {
				var found = firstLevelBased(component.value());
				if (found.isPresent()) {
					return found;
				}
			}
			return Optional.empty();
		}
		if (value instanceof List<?> list) {
			return list.stream().map(VanillaRanks::firstLevelBased).flatMap(Optional::stream).findFirst();
		}
		if (value instanceof Optional<?> optional) {
			return optional.flatMap(VanillaRanks::firstLevelBased);
		}
		if (value instanceof Holder.Direct<?> direct) {
			return firstLevelBased(direct.value());
		}
		if (!(value instanceof Record record)) {
			return Optional.empty();
		}
		try {
			for (RecordComponent component : record.getClass().getRecordComponents()) {
				Method accessor = component.getAccessor();
				accessor.setAccessible(true);
				var found = firstLevelBased(accessor.invoke(record));
				if (found.isPresent()) {
					return found;
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Can't read the enchantment effect " + record, e);
		}
		return Optional.empty();
	}

	/**
	 * Fortune, Looting and Luck of the Sea: the rank's value as a level, its fraction a chance of the next one. Others
	 * keep their level. {@code enchantment} may be the vanilla one whose copy's rank was asked for.
	 */
	public static int rolledLevel(Holder<Enchantment> enchantment, int level, RandomSource random) {
		var key = enchantment.unwrapKey().map(vanilla -> copyOf(vanilla).orElse(vanilla)).orElse(null);
		if (level <= 0 || key == null || !FRACTIONAL.contains(key)) {
			return level;
		}
		double value = value(key, level);
		int whole = (int) Math.floor(value);
		return whole + (random.nextDouble() < value - whole ? 1 : 0);
	}

	/** Luck of the Sea: the rank's luck as a level and a chance of one more. */
	public static int fishingLuck(int luck, ItemStack rod, RandomSource random) {
		int rank = rank(rod, LUCK_OF_THE_SEA);
		return rank == 0 ? luck : luck - (int) value(LUCK_OF_THE_SEA, rank)
				+ rolledLevel(rod.getEnchantments().keySet().stream().filter(e -> e.is(LUCK_OF_THE_SEA)).findFirst().orElseThrow(), rank, random);
	}

	/** Multishot's extra arrows: one per full 100%, the rest a chance of one more, at most two. */
	public static int multishotExtra(ItemStack weapon, RandomSource random) {
		int multishot = rank(weapon, MULTISHOT);
		if (multishot == 0) {
			return 0;
		}
		double value = value(MULTISHOT, multishot);
		int extra = (int) Math.floor(value) + (random.nextDouble() < value - Math.floor(value) ? 1 : 0);
		return Math.min(MULTISHOT_MAX_EXTRA, extra);
	}

	/** An extra Multishot arrow: half damage, and it hits through the cooldown the first arrow left. */
	public static void multishotArrow(AbstractArrow arrow, double baseDamage) {
		arrow.addTag(MULTISHOT_TAG);
		arrow.setBaseDamage(baseDamage * MULTISHOT_DAMAGE);
	}

	public static void register() {
		// chests, fishing, mob gear, vaults and every other loot get Primordial's enchantments in place of vanilla's
		net.fabricmc.fabric.api.loot.v3.LootTableEvents.MODIFY_DROPS.register((table, context, drops) ->
				drops.forEach(stack -> convert(stack, context.getLevel().registryAccess())));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (source.getDirectEntity() instanceof ThrownTrident trident && !source.is(Elements.ELEMENT) && victim.level() instanceof ServerLevel level
					&& level.canSeeSky(victim.blockPosition())) {
				channel(level, trident, victim.blockPosition());
			}
		});
	}

	/** The rank of a Primordial enchantment on the item, or 0. */
	static int rank(ItemStack stack, ResourceKey<Enchantment> key) {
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
		int flame = rank(arrow.getWeaponItem(), FLAME);
		return flame > 0 ? (float) value(FLAME, flame) : seconds;
	}

	/**
	 * Infinity: the rank's value is the chance plain arrows are saved (always from V); past 100%, the rest is the
	 * chance tipped and spectral arrows are saved too, always at X. {@code used} is vanilla's count, {@code count} the
	 * count before enchantments.
	 */
	public static int ammoUse(ItemStack weapon, ItemStack ammo, int count, int used) {
		int infinity = rank(weapon, INFINITY);
		if (infinity == 0) {
			return used;
		}
		double chance = value(INFINITY, infinity);
		double roll = ThreadLocalRandom.current().nextDouble();
		if (ammo.is(Items.ARROW)) {
			return roll < chance ? used : count;
		}
		return roll < chance - 1 ? 0 : used;
	}

	/**
	 * What a block's drops are rolled with: a bare hand when the tool is Broken. Silk Touch below V works by chance, a
	 * fifth per rank; when it doesn't, blocks drop as if broken without it.
	 */
	public static ItemStack dropsTool(ItemStack tool) {
		if (tool.isBroken()) {
			return ItemStack.EMPTY;
		}
		int silk = rank(tool, SILK_TOUCH);
		if (silk == 0 || silk >= SILK_TOUCH_SURE || ThreadLocalRandom.current().nextDouble() < silk / (double) SILK_TOUCH_SURE) {
			return tool;
		}
		ItemStack without = tool.copy();
		net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(without, enchantments -> enchantments.removeIf(e -> e.is(SILK_TOUCH)));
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
		int channeling = rank(trident.getWeaponItem(), CHANNELING);
		if (channeling == 0) {
			return;
		}
		double value = value(CHANNELING, channeling);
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
