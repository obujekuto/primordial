package obujekuto.primordial.world;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ToolEffects;

/**
 * Plants that shears stopped from growing, remembered per chunk until the block is gone. Bone meal still works on them.
 * Bamboo stalks need no memory: their top block has a vanilla state for being done growing.
 */
public final class ShearedPlants {
	private static final TagKey<Block> STOPPED_BY_SHEARS = TagKey.create(Registries.BLOCK, Primordial.id("stopped_by_shears"));
	/** Vines stop as a whole patch, up to this many blocks. */
	private static final int MAX_VINES = 256;

	private ShearedPlants() {
	}

	/** Stops the clicked plant from growing. False when it isn't such a plant, is fully grown or was stopped before. */
	public static boolean shear(ServerLevel level, UseOnContext context) {
		BlockPos clicked = context.getClickedPos();
		BlockState state = level.getBlockState(clicked);
		List<BlockPos> stopped = new ArrayList<>();
		if (state.is(Blocks.BAMBOO)) {
			BlockPos top = clicked;
			while (level.getBlockState(top.above()).is(Blocks.BAMBOO)) {
				top = top.above();
			}
			BlockState topState = level.getBlockState(top);
			if (topState.getValue(BambooStalkBlock.STAGE) == BambooStalkBlock.STAGE_GROWING) {
				level.setBlockAndUpdate(top, topState.setValue(BambooStalkBlock.STAGE, BambooStalkBlock.STAGE_DONE_GROWING));
				stopped.add(top);
			}
		} else if (state.is(STOPPED_BY_SHEARS)) {
			List<BlockPos> plants = new ArrayList<>();
			// only the lower half of a pitcher crop grows
			plants.add(state.getBlock() instanceof PitcherCropBlock && state.getValue(PitcherCropBlock.HALF) == DoubleBlockHalf.UPPER ? clicked.below() : clicked);
			if (state.is(Blocks.VINE)) {
				plants.addAll(ToolEffects.connected(clicked, MAX_VINES - 1, false, pos -> level.getBlockState(pos).is(Blocks.VINE)));
			}
			for (BlockPos pos : plants) {
				LevelChunk chunk = level.getChunkAt(pos);
				if (level.getBlockState(pos).isRandomlyTicking()
						&& chunk.getAttachedOrCreate(PrimordialData.SHEARED_PLANTS, LongOpenHashSet::new).add(pos.asLong())) {
					chunk.markUnsaved();
					stopped.add(pos);
				}
			}
		}
		if (stopped.isEmpty()) {
			return false;
		}
		if (context.getPlayer() instanceof ServerPlayer player) {
			CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(player, clicked, context.getItemInHand());
			context.getItemInHand().hurtAndBreak(1, player, context.getHand());
		}
		level.playSound(null, clicked, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1, 1);
		stopped.forEach(pos -> showStopped(level, pos));
		return true;
	}

	/** The sparks of waxed copper, which also stays as it is; bone meal's green ones would say the plant grew. */
	public static void showStopped(ServerLevel level, BlockPos pos) {
		level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0);
	}

	public static boolean isStopped(ServerLevel level, BlockPos pos, BlockState state) {
		if (!state.is(STOPPED_BY_SHEARS)) {
			return false;
		}
		LongOpenHashSet sheared = level.getChunkAt(pos).getAttached(PrimordialData.SHEARED_PLANTS);
		return sheared != null && sheared.contains(pos.asLong());
	}

	/** Whatever is planted here next grows again. */
	public static void forget(LevelChunk chunk, BlockPos pos) {
		LongOpenHashSet sheared = chunk.getAttached(PrimordialData.SHEARED_PLANTS);
		if (sheared != null && sheared.remove(pos.asLong())) {
			chunk.markUnsaved();
		}
	}
}
