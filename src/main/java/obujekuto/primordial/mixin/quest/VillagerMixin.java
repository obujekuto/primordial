package obujekuto.primordial.mixin.quest;

import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public class VillagerMixin {
	@Inject(method = "startTrading", at = @At("HEAD"))
	private void primordial$offerQuestBook(Player player, CallbackInfo ci) {
		Quests.offer((Villager) (Object) this, player);
	}
}
