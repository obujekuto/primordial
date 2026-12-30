package obujekuto.primordial.mixin.quest;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.advancements.triggers.BrewedPotionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.alchemy.PotionContents;
import obujekuto.primordial.brewing.Dose;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brew quests: a target is a potion of any rank and duration, or one of its effects. */
@Mixin(BrewedPotionTrigger.class)
public class BrewedPotionTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, PotionContents potion, CallbackInfo ci) {
		Set<String> ids = new HashSet<>();
		potion.getAllEffects().forEach(effect -> ids.add(effect.getEffect().getRegisteredName()));
		Dose.of(potion).forEach(dose -> ids.add("minecraft:" + dose.kind().id));
		Quests.progress(player, QuestTask.Type.BREW, task -> ids.stream().anyMatch(task::has), 1);
	}
}
