package obujekuto.primordial.mixin.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Trial quests: every player a trial spawner saw when its last wave is cleared. */
@Mixin(TrialSpawnerState.class)
public class TrialSpawnerStateMixin {
	@Inject(method = "tickAndGetNext", at = @At("RETURN"))
	private void primordial$quest(BlockPos pos, TrialSpawner spawner, ServerLevel level, CallbackInfoReturnable<TrialSpawnerState> cir) {
		if ((Object) this == TrialSpawnerState.ACTIVE && cir.getReturnValue() == TrialSpawnerState.WAITING_FOR_REWARD_EJECTION) {
			for (var uuid : spawner.getStateData().pack().detectedPlayers()) {
				if (level.getPlayerByUUID(uuid) instanceof ServerPlayer player) {
					Quests.progress(player, QuestTask.Type.TRIAL, task -> true, 1);
				}
			}
		}
	}
}
