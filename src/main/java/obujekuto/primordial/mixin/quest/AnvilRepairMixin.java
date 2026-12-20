package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Repair quests: an item taken from an anvil less damaged than it went in. */
@Mixin(AnvilMenu.class)
public class AnvilRepairMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$quest(Player player, ItemStack result, CallbackInfo ci) {
		ItemStack input = ((AnvilMenu) (Object) this).getSlot(0).getItem();
		if (player instanceof ServerPlayer serverPlayer && input.is(result.getItem()) && result.getDamageValue() < input.getDamageValue()) {
			Quests.progress(serverPlayer, QuestTask.Type.REPAIR, task -> task.has(result), 1);
		}
	}
}
