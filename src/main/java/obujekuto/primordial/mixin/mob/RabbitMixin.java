package obujekuto.primordial.mixin.mob;

import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.level.ServerLevelAccessor;
import obujekuto.primordial.mob.KillerBunny;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A rabbit spawning naturally or with a new chunk may become The Killer Bunny, after vanilla picks its variant. */
@Mixin(Rabbit.class)
public class RabbitMixin {
	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void primordial$killerBunny(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData groupData,
			CallbackInfoReturnable<SpawnGroupData> cir) {
		if (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) {
			KillerBunny.maybeTurn((Rabbit) (Object) this, level);
		}
	}
}
