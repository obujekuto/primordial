package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clicking a Quest Book trade's result past the limit is refused. A Quest Book put in any slot outside the player's own inventory (a chest,
 * a crafting grid, an anvil) is gone.
 */
@Mixin(AbstractContainerMenu.class)
public class AbstractContainerMenuMixin {
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void primordial$refuseQuestBook(int slotIndex, int button, ContainerInput input, Player player, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer && slotIndex >= 0
				&& ((AbstractContainerMenu) (Object) this).getSlot(slotIndex) instanceof MerchantResultSlot slot
				&& QuestData.get(slot.getItem()).isPresent() && !Quests.canTake(player)) {
			Quests.refuse(serverPlayer);
			ci.cancel();
		}
	}

	@Inject(method = "broadcastChanges", at = @At("HEAD"))
	private void primordial$abandonQuestBooks(CallbackInfo ci) {
		for (Slot slot : ((AbstractContainerMenu) (Object) this).slots) {
			if (!(slot.container instanceof Inventory) && !(slot instanceof MerchantResultSlot) && QuestData.get(slot.getItem()).isPresent()) {
				slot.set(ItemStack.EMPTY);
			}
		}
	}
}
