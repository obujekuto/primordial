package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.EnchantedItemTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enchant quests: the enchanted item (a book counts as "book"), spending at least the task's levels. */
@Mixin(EnchantedItemTrigger.class)
public class EnchantedItemTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack stack, int levels, CallbackInfo ci) {
		Quests.progress(player, QuestTask.Type.ENCHANT, task -> (task.has(stack) || stack.is(Items.ENCHANTED_BOOK) && task.has("minecraft:book"))
				&& levels >= (task.with().isEmpty() ? 0 : Integer.parseInt(task.with())), 1);
	}
}
