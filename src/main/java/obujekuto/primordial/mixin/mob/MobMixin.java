package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobModifiers;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public class MobMixin {
	@Shadow
	@Final
	protected GoalSelector goalSelector;

	/** Rapid: running goals (attack cooldowns among them) sometimes tick twice, so the mob shoots more often. */
	@Inject(method = "serverAiStep", at = @At("TAIL"))
	private void primordial$rapid(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		double rapid = MobModifiers.value(self, "rapid");
		if (rapid > 0 && self.getRandom().nextDouble() < rapid) {
			goalSelector.tickRunningGoals(true);
		}
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void primordial$tickModifiers(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (!self.level().isClientSide() && self.tickCount % 20 == 0) {
			MobModifiers.tick(self);
		}
	}

	/** Spawner mobs never drop shards or modified items. */
	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void primordial$markSpawnerMobs(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		if (reason == EntitySpawnReason.SPAWNER || reason == EntitySpawnReason.TRIAL_SPAWNER) {
			((Mob) (Object) this).setAttached(PrimordialData.FROM_SPAWNER, true);
		}
	}

	/** Sunproof undead don't burn in daylight. */
	@ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
	private boolean primordial$sunproof(boolean original) {
		return original && !MobModifiers.has((Mob) (Object) this, "sunproof");
	}
}
