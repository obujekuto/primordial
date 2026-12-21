package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.TargetBlockTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hit-target quests: a bullseye, the strongest signal a target block gives. */
@Mixin(TargetBlockTrigger.class)
public class TargetBlockTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, Entity projectile, Vec3 hit, int signalStrength, CallbackInfo ci) {
		if (signalStrength >= 15) {
			Quests.progress(player, QuestTask.Type.HIT_TARGET, task -> true, 1);
		}
	}
}
