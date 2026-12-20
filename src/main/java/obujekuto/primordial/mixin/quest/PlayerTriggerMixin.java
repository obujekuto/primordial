package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Raid quests: every hero of a won raid. */
@Mixin(PlayerTrigger.class)
public class PlayerTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, CallbackInfo ci) {
		if ((Object) this == CriteriaTriggers.RAID_WIN) {
			Quests.progress(player, QuestTask.Type.RAID, task -> true, 1);
		}
	}
}
