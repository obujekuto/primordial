package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.SummonedEntityTrigger;
import net.minecraft.world.entity.Entity;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SummonedEntityTrigger.class)
public class SummonedEntityTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, Entity entity, CallbackInfo ci) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
		Quests.progress(player, QuestTask.Type.SUMMON, task -> task.targets().contains(id), 1);
	}
}
