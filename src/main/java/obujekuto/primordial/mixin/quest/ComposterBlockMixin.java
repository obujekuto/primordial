package obujekuto.primordial.mixin.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.Compostable;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Compost quests: each item a player puts in a composter. */
@Mixin(ComposterBlock.class)
public class ComposterBlockMixin {
	@Inject(method = "addLayer", at = @At("HEAD"))
	private static void primordial$quest(Entity source, BlockState state, ServerLevel level, BlockPos pos, Compostable compostable,
			CallbackInfoReturnable<BlockState> cir) {
		if (source instanceof ServerPlayer player) {
			Quests.progress(player, QuestTask.Type.COMPOST, task -> true, 1);
		}
	}
}
