package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.BrewedPotionTrigger;
import net.minecraft.world.item.alchemy.PotionContents;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewedPotionTrigger.class)
public class BrewedPotionTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, PotionContents potion, CallbackInfo ci) {
		java.util.Set<String> effects = new java.util.HashSet<>();
		potion.getAllEffects().forEach(effect -> effects.add(effect.getEffect().getRegisteredName()));
		Quests.progress(player, QuestTask.Type.BREW, task -> task.targets().stream().anyMatch(effects::contains), 1);
	}
}
