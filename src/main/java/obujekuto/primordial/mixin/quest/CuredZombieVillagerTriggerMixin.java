package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.CuredZombieVillagerTrigger;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CuredZombieVillagerTrigger.class)
public class CuredZombieVillagerTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, Zombie zombie, Villager villager, CallbackInfo ci) {
		String id = BuiltInRegistries.ENTITY_TYPE.getKey(zombie.getType()).toString();
		Quests.progress(player, QuestTask.Type.CURE, task -> task.targets().contains(id), 1);
	}
}
