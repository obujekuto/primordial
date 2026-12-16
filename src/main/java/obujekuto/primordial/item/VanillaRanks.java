package obujekuto.primordial.item;

import java.util.List;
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
 * Ranks for vanilla's one-level enchantments, with rank V working like vanilla, lower ranks weaker and higher ranks
 * stronger. Mending, Aqua Affinity, Multishot and Silk Touch's block XP change through their vanilla effects; Flame,
 * Infinity, Silk Touch's drops and Channeling are handled in code.
 */
public final class VanillaRanks {
	/** The rank that matches the vanilla enchantment. */
	private static final int VANILLA = 5;
	/** Multishot's extra arrows by rank: vanilla's two at V, five at X. */
	private static final List<Float> MULTISHOT_EXTRA = List.of(1f, 1f, 1f, 1f, 2f, 3f, 3f, 4f, 4f, 5f);
	/**
	 * Quick Charge's change to the 1.25 s crossbow charge by rank: vanilla's steps up to III, then smaller ones down to
	 * 0.2 s at X. Vanilla's own step at V would load instantly, and past V never.
	 */
	static final List<Float> QUICK_CHARGE = List.of(-0.25f, -0.5f, -0.75f, -0.8f, -0.85f, -0.9f, -0.94f, -0.98f, -1.02f, -1.05f);
	/** Share of a block's XP kept by Silk Touch by rank: none up to V, all at X. */
	private static final List<Float> SILK_TOUCH_XP = List.of(0f, 0f, 0f, 0f, 0f, 0.2f, 0.4f, 0.6f, 0.8f, 1f);

	private VanillaRanks() {
	}

	/** Replaces the vanilla effects that scale with rank. */
	static void rankEffects(ResourceKey<Enchantment> key, Enchantment.Builder builder, EnchantmentBuilderAccessor accessor) {
		if (key.equals(Enchantments.MENDING)) {
			accessor.primordial$effects(EnchantmentEffectComponents.REPAIR_WITH_XP).clear();
			builder.withEffect(EnchantmentEffectComponents.REPAIR_WITH_XP, new MultiplyValue(LevelBasedValue.perLevel(0.4f, 0.4f)));
		} else if (key.equals(Enchantments.AQUA_AFFINITY)) {
			// Underwater mining speed: 0.2 × (1 + 0.8 × rank), the land speed at V.
			accessor.primordial$effects(EnchantmentEffectComponents.ATTRIBUTES).clear();
			builder.withEffect(EnchantmentEffectComponents.ATTRIBUTES, new EnchantmentAttributeEffect(Identifier.withDefaultNamespace("enchantment.aqua_affinity"),
					Attributes.SUBMERGED_MINING_SPEED, LevelBasedValue.perLevel(0.8f, 0.8f), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (key.equals(Enchantments.MULTISHOT)) {
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_COUNT).clear();
			accessor.primordial$effects(EnchantmentEffectComponents.PROJECTILE_SPREAD).clear();
			builder.withEffect(EnchantmentEffectComponents.PROJECTILE_COUNT, new AddValue(LevelBasedValue.lookup(MULTISHOT_EXTRA, LevelBasedValue.constant(MULTISHOT_EXTRA.getLast()))));
			List<Float> spread = MULTISHOT_EXTRA.stream().map(extra -> extra * 5).toList();
			builder.withEffect(EnchantmentEffectComponents.PROJECTILE_SPREAD, new AddValue(LevelBasedValue.lookup(spread, LevelBasedValue.constant(spread.getLast()))));
		} else if (key.equals(Enchantments.SILK_TOUCH)) {
			accessor.primordial$effects(EnchantmentEffectComponents.BLOCK_EXPERIENCE).clear();
			builder.withEffect(EnchantmentEffectComponents.BLOCK_EXPERIENCE, new MultiplyValue(LevelBasedValue.lookup(SILK_TOUCH_XP, LevelBasedValue.constant(1))));
		} else if (key.equals(Enchantments.CHANNELING)) {
			accessor.primordial$effects(EnchantmentEffectComponents.POST_ATTACK).clear();
			accessor.primordial$effects(EnchantmentEffectComponents.HIT_BLOCK).clear();
		}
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

	/** Flame: a burning arrow sets its target alight for one second per rank. */
	public static float flameSeconds(AbstractArrow arrow, float seconds) {
		int flame = rank(arrow.getWeaponItem(), Enchantments.FLAME);
		return flame > 0 ? flame : seconds;
	}

	/**
	 * Infinity: below V, plain arrows are saved by chance (a fifth per rank); above V, tipped and spectral arrows are
	 * saved by chance too, always at X. {@code used} is vanilla's count, {@code count} the count before enchantments.
	 */
	public static int ammoUse(ItemStack weapon, ItemStack ammo, int count, int used) {
		int infinity = rank(weapon, Enchantments.INFINITY);
		if (infinity == 0) {
			return used;
		}
		double roll = ThreadLocalRandom.current().nextDouble();
		if (ammo.is(Items.ARROW)) {
			return roll < infinity / (double) VANILLA ? used : count;
		}
		return roll < (infinity - VANILLA) / (double) VANILLA ? 0 : used;
	}

	/** Silk Touch below V works by chance, a fifth per rank; when it doesn't, blocks drop as if broken without it. */
	public static ItemStack silkTouchTool(ItemStack tool) {
		int silk = rank(tool, Enchantments.SILK_TOUCH);
		if (silk == 0 || silk >= VANILLA || ThreadLocalRandom.current().nextDouble() < silk / (double) VANILLA) {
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
	 * Channeling calls lightning: in a thunderstorm with a fifth of a chance per rank, always from V; above V also in
	 * rain, a fifth more per rank above V.
	 */
	private static void channel(ServerLevel level, ThrownTrident trident, BlockPos pos) {
		int channeling = rank(trident.getWeaponItem(), Enchantments.CHANNELING);
		double chance = level.isThundering() ? channeling / (double) VANILLA
				: level.isRainingAt(pos) ? (channeling - VANILLA) / (double) VANILLA : 0;
		if (channeling == 0 || ThreadLocalRandom.current().nextDouble() >= chance) {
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
