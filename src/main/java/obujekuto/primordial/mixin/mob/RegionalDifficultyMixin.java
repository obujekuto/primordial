package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.mob.Danger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Everything vanilla scales by regional difficulty (mob armor, enchanted gear, patrol sizes, skeleton traps) follows
 * {@link Danger} instead: vanilla makes land harder the longer players live there, Primordial safer.
 */
@Mixin({ServerLevel.class, WorldGenRegion.class})
public class RegionalDifficultyMixin {
	@ModifyReturnValue(method = "getCurrentDifficultyAt", at = @At("RETURN"))
	private DifficultyInstance primordial$followDanger(DifficultyInstance original, BlockPos pos) {
		if (!PrimordialConfig.get().systems().danger()) {
			return original;
		}
		ServerLevel level = ((ServerLevelAccessor) this).getLevel();
		// a chunk still generating or not loaded has no settled time to read
		boolean loaded = (Object) this instanceof ServerLevel && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
		return Danger.difficulty(level, pos, loaded ? Danger.at(level, pos) : Danger.wild(level, pos));
	}
}
