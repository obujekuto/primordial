package obujekuto.primordial.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.world.WorldTweaks;

/**
 * Tool enchantments that reach past the block broken or used: Felling, Veining, Harvesting and Tilling, and what
 * Sifting and Prospecting find in the block's drops.
 */
public final class ToolEffects {
	private static final List<Item> PROSPECTS = List.of(Items.COAL, Items.RAW_COPPER, Items.RAW_IRON);
	/** Set while Felling or Veining breaks more blocks, so those breaks don't spread again. */
	private static boolean spreading;

	private ToolEffects() {
	}

	public static void register() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (spreading || !(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) {
				return;
			}
			ItemStack tool = player.getMainHandItem();
			if (state.is(BlockTags.LOGS) && !player.isShiftKeyDown()) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "felling"), true, p -> server.getBlockState(p).is(BlockTags.LOGS)));
			} else if (state.is(ConventionalBlockTags.ORES) && !player.isShiftKeyDown()) {
				breakAll(serverPlayer, connected(pos, (int) ItemEffects.value(tool, "veining"), false, p -> server.getBlockState(p).is(state.getBlock())));
			} else if (WorldTweaks.replanted(state) != null) {
				for (BlockPos crop : connected(pos, (int) ItemEffects.value(tool, "harvesting"), false, p -> WorldTweaks.replanted(server.getBlockState(p)) != null)) {
					WorldTweaks.harvest(server, crop, player);
				}
			}
		});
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

	/** Tilling hoes also till the tillable blocks around the one just tilled, one durability each; not while sneaking. */
	public static void till(UseOnContext context) {
		Player player = context.getPlayer();
		ItemStack hoe = context.getItemInHand();
		BlockPos start = context.getClickedPos();
		if (player == null || player.isShiftKeyDown() || !(context.getLevel() instanceof ServerLevel level) || !level.getBlockState(start).is(Blocks.FARMLAND)) {
			return;
		}
		int tilling = (int) ItemEffects.value(hoe, "tilling");
		List<BlockPos> blocks = connected(start, tilling, false, pos -> pos.getY() == start.getY() && level.getBlockState(pos).is(BlockTags.TURNS_INTO_FARMLAND)
				&& level.getBlockState(pos.above()).isAir());
		for (BlockPos pos : blocks) {
			if (hoe.isEmpty() || hoe.isBroken()) {
				return;
			}
			level.setBlockAndUpdate(pos, Blocks.FARMLAND.defaultBlockState());
			hoe.hurtAndBreak(1, player, context.getHand());
		}
		if (!blocks.isEmpty()) {
			level.playSound(null, start, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1, 1);
		}
	}

	/** Sifting shovels find flint in gravel, clay in sand and bones in dirt; Prospecting pickaxes find coal, copper or iron in stone. */
	public static List<ItemStack> finds(List<ItemStack> drops, ServerLevel level, BlockState state, ItemStack tool) {
		Item sifted = state.is(Blocks.GRAVEL) ? Items.FLINT : state.is(BlockTags.SAND) ? Items.CLAY_BALL : state.is(BlockTags.DIRT) ? Items.BONE : null;
		if (sifted != null && level.getRandom().nextDouble() < ItemEffects.value(tool, "sifting")) {
			drops.add(new ItemStack(sifted));
		}
		if (state.is(BlockTags.BASE_STONE_OVERWORLD) && level.getRandom().nextDouble() < ItemEffects.value(tool, "prospecting")) {
			drops.add(new ItemStack(PROSPECTS.get(level.getRandom().nextInt(PROSPECTS.size()))));
		}
		return drops;
	}
}
