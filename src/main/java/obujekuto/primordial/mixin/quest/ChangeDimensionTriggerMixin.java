package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visit quests: entering a dimension. */
@Mixin(ChangeDimensionTrigger.class)
public class ChangeDimensionTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ResourceKey<Level> from, ResourceKey<Level> to, CallbackInfo ci) {
		Quests.progress(player, QuestTask.Type.VISIT, task -> task.has(to.identifier().toString()), 1);
	}
}
