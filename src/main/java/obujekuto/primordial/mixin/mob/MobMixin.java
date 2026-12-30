package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ServerLevelAccessor;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobModifiers;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Final;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.entity.MobCategory;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public class MobMixin {
	@Unique
	private static final ThreadLocal<Boolean> primordial$spawningExtra = ThreadLocal.withInitial(() -> false);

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

	/** Frost: goals skip some of their ticks, so attacks come slower. */
	@WrapOperation(method = "serverAiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V", ordinal = 1))
	private void primordial$frost(GoalSelector goals, boolean all, Operation<Void> original) {
		if (!obujekuto.primordial.item.Elements.skipsGoals((Mob) (Object) this)) {
			original.call(goals, all);
		}
	}

	@WrapOperation(method = "serverAiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V", ordinal = 1))
	private void primordial$frost(GoalSelector goals, Operation<Void> original) {
		if (!obujekuto.primordial.item.Elements.skipsGoals((Mob) (Object) this)) {
			original.call(goals);
		}
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void primordial$tickModifiers(CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		if (self.level().isClientSide()) {
			return;
		}
		if (obujekuto.primordial.mob.Stun.stunned(self)) {
			obujekuto.primordial.mob.Stun.daze(self);
		}
		if (self.tickCount % 20 == 0) {
			MobModifiers.tick(self);
		}
	}

	/** Rare and stronger mobs leave gear on the ground. */
	@WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;wantsToPickUp(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean primordial$leaveGear(Mob self, ServerLevel level, ItemStack stack, Operation<Boolean> original) {
		return !obujekuto.primordial.mob.MobRarity.leavesGear(self, stack) && original.call(self, level, stack);
	}

	/**
	 * Mobs from spawners, spawn eggs, breeding and commands are stored as Common before they enter the world, so they never
	 * roll a rarity: none of them can be farmed for Rare and stronger.
	 */
	@Inject(method = "finalizeSpawn", at = @At("HEAD"))
	private void primordial$markMadeMobs(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
			SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		if (reason == EntitySpawnReason.SPAWNER || reason == EntitySpawnReason.TRIAL_SPAWNER || reason == EntitySpawnReason.SPAWN_ITEM_USE
				|| reason == EntitySpawnReason.DISPENSER || reason == EntitySpawnReason.BREEDING || reason == EntitySpawnReason.COMMAND) {
			((Mob) (Object) this).setAttached(PrimordialData.MOB, obujekuto.primordial.core.data.MobData.COMMON);
		}
	}

	/** Winter nights bring a second monster with some natural spawns, while the monster cap has room. */
	@Inject(method = "finalizeSpawn", at = @At("TAIL"))
	private void primordial$winterNightSpawns(ServerLevelAccessor accessor, DifficultyInstance difficulty, EntitySpawnReason reason,
			SpawnGroupData groupData, CallbackInfoReturnable<SpawnGroupData> cir) {
		Mob self = (Mob) (Object) this;
		ServerLevel level = accessor.getLevel();
		if (primordial$spawningExtra.get() || reason != EntitySpawnReason.NATURAL || !(self instanceof Enemy) || !level.isDarkOutside()
				|| level.dimension() != Level.OVERWORLD || Seasons.current(level) != Season.WINTER
				|| level.getRandom().nextDouble() >= PrimordialConfig.get().seasons().winterNightSpawns()) {
			return;
		}
		NaturalSpawner.SpawnState spawns = level.getChunkSource().getLastSpawnState();
		// vanilla's global cap: per-chunk limit × spawnable chunks ÷ 17²
		if (spawns != null && spawns.getMobCategoryCounts().getInt(MobCategory.MONSTER)
				>= MobCategory.MONSTER.getMaxInstancesPerChunk() * spawns.getSpawnableChunkCount() / 289) {
			return;
		}
		Entity extra = self.getType().create(level, EntitySpawnReason.NATURAL);
		if (extra instanceof Mob mob) {
			mob.snapTo(self.getX(), self.getY(), self.getZ(), level.getRandom().nextFloat() * 360, 0);
			primordial$spawningExtra.set(true);
			try {
				mob.finalizeSpawn(accessor, difficulty, EntitySpawnReason.NATURAL, null);
			} finally {
				primordial$spawningExtra.set(false);
			}
			level.addFreshEntityWithPassengers(mob);
		}
	}

	/** Sunproof undead don't catch fire in daylight; with a value below 100% they burn for less. */
	@ModifyReturnValue(method = "isSunBurnTick", at = @At("RETURN"))
	private boolean primordial$sunproof(boolean original) {
		Mob self = (Mob) (Object) this;
		return original && MobModifiers.value(self, "sunproof") < 1;
	}
}
