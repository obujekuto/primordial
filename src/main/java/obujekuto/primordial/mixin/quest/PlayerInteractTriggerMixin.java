package obujekuto.primordial.mixin.quest;

import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.PlayerInteractTrigger;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shear quests by the sheep's color, dye quests on sheep, and feed quests: food a mob takes from the player's hand. */
@Mixin(PlayerInteractTrigger.class)
public class PlayerInteractTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack stack, Entity entity, CallbackInfo ci) {
		if ((Object) this != CriteriaTriggers.PLAYER_INTERACTED_WITH_ENTITY) {
			return;
		}
		if (stack.is(Items.SHEARS) && entity instanceof Sheep sheep) {
			String color = sheep.getColor().getSerializedName();
			Quests.progress(player, QuestTask.Type.SHEAR, task -> task.has(color), 1);
		} else if (stack.getItem() instanceof DyeItem && entity instanceof Sheep) {
			Quests.progress(player, QuestTask.Type.DYE, task -> task.has(entity), 1);
		} else if (entity instanceof Animal animal ? animal.isFood(stack) : stack.has(DataComponents.FOOD)) {
			Quests.progress(player, QuestTask.Type.FEED, task -> task.has(entity), 1);
		}
	}
}
