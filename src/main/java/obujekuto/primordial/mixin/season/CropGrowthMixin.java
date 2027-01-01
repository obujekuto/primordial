package obujekuto.primordial.mixin.season;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.season.Seasons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crop growth follows {@link Seasons#cropGrowth}: below 1 some growth ticks are skipped, above 1 some run twice. */
@Mixin({CropBlock.class, StemBlock.class, SweetBerryBushBlock.class, CocoaBlock.class, PitcherCropBlock.class})
public class CropGrowthMixin {
	@Unique
	private static final ThreadLocal<Boolean> primordial$extraTick = ThreadLocal.withInitial(() -> false);

	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void primordial$seasonalGrowth(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
		if (primordial$extraTick.get()) {
			return;
		}
		double growth = Seasons.cropGrowth(level, pos);
		if (growth < 1 && random.nextDouble() >= growth) {
			ci.cancel();
		} else if (growth > 1 && random.nextDouble() < growth - 1) {
			primordial$extraTick.set(true);
			try {
				state.randomTick(level, pos, random);
			} finally {
				primordial$extraTick.set(false);
			}
		}
	}
}
