package obujekuto.primordial.mixin.quest;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import obujekuto.primordial.quest.QuestData;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No Quest Book past the most a player may hold. */
@Mixin(MerchantResultSlot.class)
public class MerchantResultSlotMixin {
	@ModifyReturnValue(method = "mayPickup", at = @At("RETURN"))
	private boolean primordial$questBookLimit(boolean may, Player player) {
		return may && (QuestData.get(((MerchantResultSlot) (Object) this).getItem()).isEmpty() || Quests.canTake(player));
	}
}
