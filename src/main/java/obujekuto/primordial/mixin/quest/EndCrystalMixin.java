package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Destroy quests: an End crystal a player breaks; with natural, only one standing on an End pillar (not placed). */
@Mixin(EndCrystal.class)
public class EndCrystalMixin {
	@Inject(method = "onDestroyedBy", at = @At("HEAD"))
	private void primordial$quest(ServerLevel level, DamageSource source, CallbackInfo ci) {
		EndCrystal self = (EndCrystal) (Object) this;
		if (source.getEntity() instanceof ServerPlayer player) {
			Quests.progress(player, QuestTask.Type.DESTROY, task -> task.has(self) && (!task.with().equals("natural") || self.showsBottom()), 1);
		}
	}
}
