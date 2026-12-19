package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.BredAnimalsTrigger;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BredAnimalsTrigger.class)
public class BredAnimalsTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, Animal parent, Animal partner, AgeableMob child, CallbackInfo ci) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(parent.getType()).toString();
		Quests.progress(player, QuestTask.Type.BREED, task -> task.targets().contains(id), 1);
	}
}
