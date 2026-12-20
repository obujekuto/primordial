package obujekuto.primordial.mixin.quest;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.advancements.triggers.BrewedPotionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.alchemy.PotionContents;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brew quests: a target is a potion (long and strong versions count) or one of its effects. */
@Mixin(BrewedPotionTrigger.class)
public class BrewedPotionTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, PotionContents potion, CallbackInfo ci) {
		Set<String> ids = new HashSet<>();
		potion.getAllEffects().forEach(effect -> ids.add(effect.getEffect().getRegisteredName()));
		potion.potion().ifPresent(holder -> ids.add(holder.getRegisteredName().replace(":long_", ":").replace(":strong_", ":")));
		Quests.progress(player, QuestTask.Type.BREW, task -> ids.stream().anyMatch(task::has), 1);
	}
}
