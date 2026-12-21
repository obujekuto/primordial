package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loom quests: a patterned banner taken from the loom's result slot. */
@Mixin(targets = "net.minecraft.world.inventory.LoomMenu$6")
public class LoomResultSlotMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$quest(Player player, ItemStack banner, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			Quests.progress(serverPlayer, QuestTask.Type.LOOM, task -> task.has(banner), 1);
		}
	}
}
