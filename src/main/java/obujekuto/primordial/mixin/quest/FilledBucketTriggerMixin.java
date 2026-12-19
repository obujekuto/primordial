package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.FilledBucketTrigger;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FilledBucketTrigger.class)
public class FilledBucketTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack item, CallbackInfo ci) {
		String id = BuiltInRegistries.ITEM.getKey(item.getItem()).toString();
		Quests.progress(player, QuestTask.Type.BUCKET, task -> task.targets().contains(id), 1);
	}
}
