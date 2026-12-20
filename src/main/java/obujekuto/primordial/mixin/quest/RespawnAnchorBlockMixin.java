package obujekuto.primordial.mixin.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Activate quests: each charge a player puts into a respawn anchor. */
@Mixin(RespawnAnchorBlock.class)
public class RespawnAnchorBlockMixin {
	@Inject(method = "charge", at = @At("HEAD"))
	private static void primordial$quest(Entity source, Level level, BlockPos pos, BlockState state, CallbackInfo ci) {
		if (source instanceof ServerPlayer player) {
			Quests.progress(player, QuestTask.Type.ACTIVATE, task -> task.has(state), 1);
		}
	}
}
