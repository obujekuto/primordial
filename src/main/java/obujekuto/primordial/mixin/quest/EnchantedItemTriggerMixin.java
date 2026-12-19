package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.EnchantedItemTrigger;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EnchantedItemTrigger.class)
public class EnchantedItemTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack stack, int levels, CallbackInfo ci) {
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		Quests.progress(player, QuestTask.Type.ENCHANT, task -> (task.targets().contains("*") || task.targets().contains(id))
				&& levels >= (task.with().isEmpty() ? 0 : Integer.parseInt(task.with())), 1);
	}
}
