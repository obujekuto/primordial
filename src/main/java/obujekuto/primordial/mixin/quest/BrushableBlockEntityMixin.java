package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brush quests: a suspicious block brushed until its item comes out. */
@Mixin(BrushableBlockEntity.class)
public class BrushableBlockEntityMixin {
	@Inject(method = "brushingCompleted", at = @At("HEAD"))
	private void primordial$quest(ServerLevel level, LivingEntity user, ItemStack brush, CallbackInfo ci) {
		if (user instanceof ServerPlayer player) {
			var state = ((BrushableBlockEntity) (Object) this).getBlockState();
			Quests.progress(player, QuestTask.Type.BRUSH, task -> task.has(state), 1);
		}
	}
}
