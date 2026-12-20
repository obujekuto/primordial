package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.TradeTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Trade quests: any finished trade except buying a Quest Book. */
@Mixin(TradeTrigger.class)
public class TradeTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, AbstractVillager villager, ItemStack result, CallbackInfo ci) {
		if (QuestData.get(result).isEmpty()) {
			Quests.progress(player, QuestTask.Type.TRADE, task -> task.has(result), 1);
		}
	}
}
