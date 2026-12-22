package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No Quest Book past the most a player may hold: picking the trade is refused, and a shift-click stops buying at the limit. */
@Mixin(MerchantMenu.class)
public class MerchantMenuMixin {
	@Shadow
	@Final
	private Merchant trader;

	@Inject(method = "tryMoveItems", at = @At("HEAD"), cancellable = true)
	private void primordial$refuseQuestBook(int index, CallbackInfo ci) {
		if (index >= 0 && index < trader.getOffers().size() && QuestData.get(trader.getOffers().get(index).getResult()).isPresent()
				&& trader.getTradingPlayer() instanceof ServerPlayer player && !Quests.canTake(player)) {
			Quests.refuse(player);
			ci.cancel();
		}
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void primordial$questBookLimit(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> cir) {
		MerchantMenu menu = (MerchantMenu) (Object) this;
		if (slotIndex == 2 && QuestData.get(menu.getSlot(2).getItem()).isPresent() && !Quests.canTake(player)) {
			cir.setReturnValue(ItemStack.EMPTY);
		}
	}
}
