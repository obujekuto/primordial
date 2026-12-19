package obujekuto.primordial.mixin.quest;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shift-clicking a trade buys again and again without asking the slot: stop at the Quest Book limit. */
@Mixin(MerchantMenu.class)
public class MerchantMenuMixin {
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void primordial$questBookLimit(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
		MerchantMenu menu = (MerchantMenu) (Object) this;
		if (slotIndex == 2 && QuestData.get(menu.getSlot(2).getItem()).isPresent() && !Quests.canTake(player)) {
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
