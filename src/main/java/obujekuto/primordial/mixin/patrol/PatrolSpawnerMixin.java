package obujekuto.primordial.mixin.patrol;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import obujekuto.primordial.patrol.Patrols;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Patrols are bigger where it's more dangerous, and members after the captain are drawn from every kind of illager ({@link Patrols}). */
@Mixin(PatrolSpawner.class)
public class PatrolSpawnerMixin {
	@WrapOperation(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;getCurrentDifficultyAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/DifficultyInstance;"))
	private DifficultyInstance primordial$sizeByDanger(ServerLevel level, BlockPos pos, Operation<DifficultyInstance> original) {
		return Patrols.difficulty(level, pos);
	}

	@WrapOperation(method = "spawnPatrolMember", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnReason;)Lnet/minecraft/world/entity/Entity;"))
	private Entity primordial$member(EntityType<?> pillager, Level level, EntitySpawnReason reason, Operation<Entity> original,
			@Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) RandomSource random, @Local(argsOnly = true) boolean captain) {
		EntityType<? extends PatrollingMonster> type = Patrols.next((ServerLevel) level, pos, random, captain);
		Entity mob = original.call(type, level, reason);
		if (mob instanceof PatrollingMonster member) {
			Patrols.joined(member);
		}
		return mob;
	}

	@WrapOperation(method = "spawnPatrolMember", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
	private void primordial$mount(ServerLevel level, Entity mob, Operation<Void> original) {
		original.call(level, mob);
		if (mob instanceof PatrollingMonster member) {
			Patrols.spawned(member);
		}
	}
}
