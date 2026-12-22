package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import obujekuto.primordial.mob.Danger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Chunks near players record how settled they are ({@link Danger}). */
@Mixin(ServerChunkCache.class)
public class ServerChunkCacheMixin {
	@Shadow
	@Final
	ServerLevel level;

	@WrapOperation(method = "tickSpawningChunk", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/chunk/LevelChunk;incrementInhabitedTime()V"))
	private void primordial$inhabited(LevelChunk chunk, Operation<Void> original) {
		original.call(chunk);
		Danger.inhabited(level, chunk);
	}
}
