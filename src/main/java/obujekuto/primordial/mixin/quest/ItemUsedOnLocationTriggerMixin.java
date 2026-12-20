package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.ItemUsedOnLocationTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Place quests by the block placed; use quests by the item used on a block. */
@Mixin(ItemUsedOnLocationTrigger.class)
public class ItemUsedOnLocationTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, BlockPos pos, ItemInstance tool, CallbackInfo ci) {
		if ((Object) this == CriteriaTriggers.PLACED_BLOCK) {
			BlockState placed = player.level().getBlockState(pos);
			Quests.progress(player, QuestTask.Type.PLACE, task -> task.has(placed), 1);
		} else if ((Object) this == CriteriaTriggers.ITEM_USED_ON_BLOCK) {
			String item = tool.typeHolder().getRegisteredName();
			Quests.progress(player, QuestTask.Type.USE, task -> task.has(item), 1);
		}
	}
}
