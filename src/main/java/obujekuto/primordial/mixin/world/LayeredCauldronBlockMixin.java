package obujekuto.primordial.mixin.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayeredCauldronBlock.class)
public class LayeredCauldronBlockMixin {
	/** Concrete powder dropped into a water cauldron becomes concrete and dirt becomes mud, the whole stack at once and without using up water. */
	@Inject(method = "entityInside", at = @At("HEAD"))
	private void primordial$soak(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise,
			CallbackInfo ci) {
		if (!(level instanceof ServerLevel server) || !state.is(Blocks.WATER_CAULDRON) || !(entity instanceof ItemEntity dropped)
				|| !(dropped.getItem().getItem() instanceof BlockItem item)) {
			return;
		}
		Block soaked;
		if (item.getBlock() instanceof ConcretePowderBlock powder) {
			soaked = ((ConcretePowderBlockAccessor) powder).primordial$concrete();
		} else if (item.getBlock().defaultBlockState().is(BlockTags.CONVERTIBLE_TO_MUD)) {
			soaked = Blocks.MUD;
		} else {
			return;
		}
		ItemStack stack = dropped.getItem();
		dropped.setItem(stack.transmuteCopy(soaked, stack.getCount()));
		server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.2, 0, 0.2, 0);
		server.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1);
	}
}
