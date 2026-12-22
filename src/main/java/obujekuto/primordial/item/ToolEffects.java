package obujekuto.primordial.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.world.WorldTweaks;

/**
 * Tool enchantments that reach past the block broken or used (Felling, Veining, Tunneling, Excavating, Pruning,
 * Harvesting, Quenching, Tilling, Trailblazing, Sowing, Torchbearing), what tools find in a block's drops, and what
 * they do while held (Momentum, Aerial, Shepherding).
 */
public final class ToolEffects {
	private static final List<Item> PROSPECTS = List.of(Items.COAL, Items.RAW_COPPER, Items.RAW_IRON);
	private static final List<Item> FRUIT = List.of(Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES);
	private static final List<Item> VEGETABLES = List.of(Items.CARROT, Items.POTATO, Items.BEETROOT);
	private static final Set<Block> GEMS = Set.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.EMERALD_ORE,
			Blocks.DEEPSLATE_EMERALD_ORE, Blocks.ANCIENT_DEBRIS);
	private static final TagKey<EntityType<?>> LIVESTOCK = TagKey.create(Registries.ENTITY_TYPE, Primordial.id("livestock"));
	private static final Identifier MOMENTUM = Primordial.id("momentum");
	private static final Identifier AERIAL = Primordial.id("aerial");
	/** Blocks in a row for Momentum's full speed, and how long after the last one it ends. */
	private static final int MOMENTUM_BLOCKS = 10;
	private static final int MOMENTUM_TICKS = 60;
	/** Blocks each player broke in a row. */
	private static final Map<UUID, Streak> STREAKS = new HashMap<>();
	/** Set while an enchantment breaks more blocks, so those breaks don't spread again. */
	private static boolean spreading;

	private record Streak(int blocks, long last) {
	}

	private ToolEffects() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STREAKS.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				miningSpeed(player);
				if (server.getTickCount() % 10 == 0) {
					shepherd(player);
				}
			}
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) {
				return;
			}
			ItemStack tool = player.getMainHandItem();
			quench(server, pos, tool);
			if (spreading) {
				return;
			}
			Streak streak = STREAKS.get(player.getUUID());
			STREAKS.put(player.getUUID(), new Streak(streak == null ? 1 : Math.min(MOMENTUM_BLOCKS, streak.blocks + 1), server.getGameTime()));
			boolean sneaking = player.isShiftKeyDown();
			if (state.is(BlockTags.LOGS) && !sneaking) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "felling"), true, p -> server.getBlockState(p).is(BlockTags.LOGS)));
			} else if (state.is(ConventionalBlockTags.ORES) && !sneaking) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "veining"), false, p -> server.getBlockState(p).is(state.getBlock())));
			} else if (WorldTweaks.replanted(state) != null) {
				for (BlockPos crop : connected(pos, (int) ItemEffects.value(tool, "harvesting"), false, p -> WorldTweaks.replanted(server.getBlockState(p)) != null)) {
					WorldTweaks.harvest(server, crop, player);
				}
			} else if (state.is(BlockTags.LEAVES) && !sneaking) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "pruning"), false, p -> server.getBlockState(p).is(BlockTags.LEAVES)));
			} else if (state.is(BlockTags.MINEABLE_WITH_SHOVEL) && !sneaking) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "excavating"), true, p -> server.getBlockState(p).is(state.getBlock())));
			} else if (stone(state)) {
				resonate(server, pos, tool);
				if (!sneaking && pos.getY() > player.getBlockY() && stone(server.getBlockState(pos.below()))
						&& server.getRandom().nextDouble() < ItemEffects.value(tool, "tunneling")) {
					breakAll(serverPlayer, List.of(pos.below()));
				}
			}
		});
	}

	private static boolean stone(BlockState state) {
		return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER);
	}

	/**
	 * Up to {@code limit} blocks joined to {@code start} (corners count) that match, nearest first; with {@code upward},
	 * only at or above the level of the block they join.
	 */
	private static List<BlockPos> connected(BlockPos start, int limit, boolean upward, Predicate<BlockPos> matches) {
		List<BlockPos> found = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>(Set.of(start));
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
		while (!queue.isEmpty() && found.size() < limit) {
			BlockPos from = queue.poll();
			for (BlockPos next : BlockPos.betweenClosed(from.offset(-1, upward ? 0 : -1, -1), from.offset(1, 1, 1))) {
				BlockPos pos = next.immutable();
				if (found.size() < limit && seen.add(pos) && matches.test(pos)) {
					found.add(pos);
					queue.add(pos);
				}
			}
		}
		return found;
	}

	/** Breaks the blocks as the player would with the held tool, using its durability, until it breaks. */
	private static void breakAll(ServerPlayer player, List<BlockPos> blocks) {
		spreading = true;
		try {
			for (BlockPos pos : blocks) {
				ItemStack tool = player.getMainHandItem();
				if (tool.isEmpty() || tool.isBroken()) {
					return;
				}
				player.gameMode.destroyBlock(pos);
			}
		} finally {
			spreading = false;
		}
	}

	/** Quenching: each lava block touching the broken one may turn to cobblestone. */
	private static void quench(ServerLevel level, BlockPos pos, ItemStack tool) {
		double quenching = ItemEffects.value(tool, "quenching");
		if (quenching <= 0) {
			return;
		}
		for (Direction direction : Direction.values()) {
			BlockPos lava = pos.relative(direction);
			if (level.getBlockState(lava).is(Blocks.LAVA) && level.getRandom().nextDouble() < quenching) {
				level.setBlockAndUpdate(lava, Blocks.COBBLESTONE.defaultBlockState());
				level.playSound(null, lava, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.5f);
			}
		}
	}

	/** Resonant: a chime when a gem ore hides within the rank's blocks, higher the closer it is. */
	private static void resonate(ServerLevel level, BlockPos pos, ItemStack tool) {
		int radius = (int) ItemEffects.value(tool, "resonant");
		if (radius > 0) {
			nearestGem(level, pos, radius).ifPresent(gem -> level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2,
					(float) Math.max(0.5, 2 - 0.2 * Math.sqrt(gem.distSqr(pos)))));
		}
	}

	public static Optional<BlockPos> nearestGem(ServerLevel level, BlockPos pos, int radius) {
		for (BlockPos near : BlockPos.withinManhattan(pos, radius)) {
			if (GEMS.contains(level.getBlockState(near).getBlock())) {
				return Optional.of(near.immutable());
			}
		}
		return Optional.empty();
	}

	/** Mining speed from Momentum (blocks broken in a row) and Aerial (a held tool and a worn elytra, off the ground). */
	static void miningSpeed(ServerPlayer player) {
		ItemStack tool = player.getMainHandItem();
		Streak streak = STREAKS.get(player.getUUID());
		if (streak != null && player.level().getGameTime() - streak.last > MOMENTUM_TICKS) {
			STREAKS.remove(player.getUUID());
			streak = null;
		}
		setSpeed(player, MOMENTUM, streak == null ? 0 : ItemEffects.value(tool, "momentum") * streak.blocks / MOMENTUM_BLOCKS);
		// off the ground, mining runs at a fifth of its speed: five times as fast is no slowdown
		setSpeed(player, AERIAL, player.onGround() ? 0
				: 4 * Math.min(1, ItemEffects.value(tool, "aerial") + ItemEffects.value(player.getItemBySlot(EquipmentSlot.CHEST), "aerial")));
	}

	private static void setSpeed(ServerPlayer player, Identifier id, double amount) {
		AttributeInstance speed = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
		AttributeModifier old = speed.getModifier(id);
		if (amount == 0 && old != null) {
			speed.removeModifier(id);
		} else if (amount != 0 && (old == null || old.amount() != amount)) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Shepherding: farm animals in range walk to the player holding the hoe; not while sneaking. */
	static void shepherd(ServerPlayer player) {
		double radius = ItemEffects.value(player.getMainHandItem(), "shepherding");
		if (radius <= 0 || player.isShiftKeyDown()) {
			return;
		}
		for (Mob animal : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius), mob -> mob.is(LIVESTOCK))) {
			if (animal.distanceToSqr(player) > 9) {
				animal.getNavigation().moveTo(player, 1.2);
			} else {
				animal.getNavigation().stop();
			}
		}
	}

	/**
	 * Tilling hoes and Trailblazing shovels also change the blocks around the one just tilled or made a path, one
	 * durability each; not while sneaking.
	 */
	public static void spreadUse(UseOnContext context) {
		Player player = context.getPlayer();
		ItemStack tool = context.getItemInHand();
		BlockPos start = context.getClickedPos();
		if (player == null || player.isShiftKeyDown() || !(context.getLevel() instanceof ServerLevel level)) {
			return;
		}
		Block made = level.getBlockState(start).getBlock();
		boolean path = made == Blocks.DIRT_PATH;
		if (!path && made != Blocks.FARMLAND) {
			return;
		}
		TagKey<Block> from = path ? BlockTags.TURNS_INTO_DIRT_PATH : BlockTags.TURNS_INTO_FARMLAND;
		List<BlockPos> blocks = connected(start, (int) ItemEffects.value(tool, path ? "trailblazing" : "tilling"), false,
				pos -> pos.getY() == start.getY() && level.getBlockState(pos).is(from) && level.getBlockState(pos.above()).isAir());
		for (BlockPos pos : blocks) {
			if (tool.isEmpty() || tool.isBroken()) {
				return;
			}
			level.setBlockAndUpdate(pos, made.defaultBlockState());
			tool.hurtAndBreak(1, player, context.getHand());
		}
		if (!blocks.isEmpty()) {
			level.playSound(null, start, path ? SoundEvents.SHOVEL_FLATTEN : SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1, 1);
		}
	}

	/** Right-clicks that do nothing in vanilla: a Sowing hoe on farmland, a Torchbearing pickaxe on any block. */
	public static InteractionResult use(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || player.isShiftKeyDown() || !(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.PASS;
		}
		ItemStack tool = context.getItemInHand();
		int sowing = (int) ItemEffects.value(tool, "sowing");
		if (sowing > 0 && level.getBlockState(context.getClickedPos()).is(Blocks.FARMLAND)) {
			return sow(level, context.getClickedPos(), sowing, player, context);
		}
		double torchbearing = ItemEffects.value(tool, "torchbearing");
		// a block in the other hand is placed by the same click
		if (torchbearing <= 0 || player.getOffhandItem().getItem() instanceof BlockItem) {
			return InteractionResult.PASS;
		}
		for (ItemStack torches : player.getInventory()) {
			if (torches.is(Items.TORCH)) {
				InteractionResult placed = ((BlockItem) Items.TORCH).place(new BlockPlaceContext(player, context.getHand(), torches.copyWithCount(1),
						new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside())));
				if (!placed.consumesAction()) {
					return InteractionResult.PASS;
				}
				if (level.getRandom().nextDouble() >= torchbearing) {
					torches.consume(1, player);
				}
				return placed;
			}
		}
		return InteractionResult.PASS;
	}

	/** Plants the other hand's seeds, or the first in the inventory, on empty farmland; the hoe wears as it does tilling. */
	private static InteractionResult sow(ServerLevel level, BlockPos start, int limit, Player player, UseOnContext context) {
		List<ItemStack> carried = new ArrayList<>(List.of(player.getOffhandItem()));
		player.getInventory().forEach(carried::add);
		ItemStack seeds = carried.stream().filter(stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CropBlock).findFirst().orElse(null);
		if (seeds == null) {
			return InteractionResult.PASS;
		}
		BlockState crop = ((BlockItem) seeds.getItem()).getBlock().defaultBlockState();
		Predicate<BlockPos> empty = pos -> pos.getY() == start.getY() && level.getBlockState(pos).is(Blocks.FARMLAND) && level.getBlockState(pos.above()).isAir();
		List<BlockPos> blocks = new ArrayList<>(connected(start, limit - 1, false, empty));
		if (empty.test(start)) {
			blocks.addFirst(start);
		}
		if (blocks.isEmpty()) {
			return InteractionResult.PASS;
		}
		for (BlockPos pos : blocks) {
			if (seeds.isEmpty() || context.getItemInHand().isBroken()) {
				break;
			}
			level.setBlockAndUpdate(pos.above(), crop);
			seeds.consume(1, player);
			context.getItemInHand().hurtAndBreak(1, player, context.getHand());
		}
		level.playSound(null, start, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1, 1);
		return InteractionResult.SUCCESS;
	}

	/**
	 * What a tool finds along with the block's own drops. Sifting: flint in gravel, clay in sand, bones in dirt.
	 * Prospecting: coal, copper or iron in stone. Unearthing: archaeology loot in dirt, sand and gravel. Foraging: fruit
	 * in leaves, vegetables in grass. Bountiful: a ripe crop's harvest again.
	 */
	public static List<ItemStack> finds(List<ItemStack> drops, ServerLevel level, BlockPos pos, BlockState state, Entity breaker, ItemStack tool) {
		Item sifted = state.is(Blocks.GRAVEL) ? Items.FLINT : state.is(BlockTags.SAND) ? Items.CLAY_BALL : state.is(BlockTags.DIRT) ? Items.BONE : null;
		if (sifted != null && level.getRandom().nextDouble() < ItemEffects.value(tool, "sifting")) {
			drops.add(new ItemStack(sifted));
		}
		if (state.is(BlockTags.BASE_STONE_OVERWORLD) && level.getRandom().nextDouble() < ItemEffects.value(tool, "prospecting")) {
			drops.add(new ItemStack(PROSPECTS.get(level.getRandom().nextInt(PROSPECTS.size()))));
		}
		double unearthing = sifted == null ? 0 : ItemEffects.value(tool, "unearthing");
		if (unearthing > 0 && breaker != null && level.getRandom().nextDouble() < 1 / unearthing) {
			var table = state.is(Blocks.GRAVEL) ? BuiltInLootTables.OCEAN_RUIN_COLD_ARCHAEOLOGY
					: state.is(BlockTags.SAND) ? BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY : BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_COMMON;
			drops.addAll(level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(new LootParams.Builder(level)
					.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).withParameter(LootContextParams.THIS_ENTITY, breaker)
					.withParameter(LootContextParams.TOOL, tool).create(LootContextParamSets.ARCHAEOLOGY)));
		}
		List<Item> forage = state.is(BlockTags.LEAVES) ? FRUIT : state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) ? VEGETABLES : null;
		if (forage != null && level.getRandom().nextDouble() < ItemEffects.value(tool, "foraging")) {
			drops.add(new ItemStack(forage.get(level.getRandom().nextInt(forage.size()))));
		}
		if (WorldTweaks.replanted(state) != null) {
			ItemEffects.bountiful(drops, tool, level.getRandom());
		}
		return drops;
	}
}
