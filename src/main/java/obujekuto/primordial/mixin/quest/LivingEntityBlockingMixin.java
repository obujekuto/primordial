package obujekuto.primordial.mixin.quest;

import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Block quests: an attack a player's raised shield stopped, by what hit it. */
@Mixin(LivingEntity.class)
public class LivingEntityBlockingMixin {
	@Inject(method = "applyItemBlocking", at = @At("RETURN"))
	private void primordial$quest(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Optional<Float>> cir) {
		if ((Object) this instanceof ServerPlayer player && cir.getReturnValue().filter(blocked -> blocked > 0).isPresent()) {
			Quests.progress(player, QuestTask.Type.BLOCK, task -> task.has("*") || source.getDirectEntity() != null && task.has(source.getDirectEntity()), 1);
		}
	}
}
