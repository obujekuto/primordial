package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpawnPlacements.class)
public class PhantomSpawnMixin {
	/** Natural phantoms spawn only in the dark under open sky: the surface at night, not caves or daylight. */
	@ModifyReturnValue(method = "checkSpawnRules", at = @At("RETURN"))
	private static boolean primordial$phantomsOnTheSurfaceAtNight(boolean allowed, @Local(argsOnly = true) EntityType<?> type,
			@Local(argsOnly = true) ServerLevelAccessor level, @Local(argsOnly = true) EntitySpawnReason reason,
			@Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) RandomSource random) {
		if (type != EntityTypes.PHANTOM || reason != EntitySpawnReason.NATURAL) {
			return allowed;
		}
		return allowed && level.canSeeSky(pos) && Monster.isDarkEnoughToSpawn(level, pos, random);
	}
}
