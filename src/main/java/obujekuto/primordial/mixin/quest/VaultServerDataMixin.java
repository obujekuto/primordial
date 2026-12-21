package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.vault.VaultServerData;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Open quests: a vault (ominous ones too) a player unlocks with a key. */
@Mixin(VaultServerData.class)
public class VaultServerDataMixin {
	@Inject(method = "addToRewardedPlayers", at = @At("HEAD"))
	private void primordial$quest(Player player, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			Quests.progress(serverPlayer, QuestTask.Type.OPEN, task -> task.has("minecraft:vault"), 1);
		}
	}
}
