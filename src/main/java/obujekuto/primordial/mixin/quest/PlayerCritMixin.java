package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Critical hit quests: vanilla jump crits and Keen crits both show the crit effect. */
@Mixin(Player.class)
public class PlayerCritMixin {
	@Inject(method = "crit", at = @At("HEAD"))
	private void primordial$quest(Entity target, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player) {
			Quests.progress(player, QuestTask.Type.CRITICAL_HIT, task -> true, 1);
		}
	}
}
