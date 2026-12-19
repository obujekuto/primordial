package obujekuto.primordial.mixin.quest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.advancements.triggers.PlayerInteractTrigger;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerInteractTrigger.class)
public class PlayerInteractTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void primordial$quest(ServerPlayer player, ItemStack stack, Entity entity, CallbackInfo ci) {
		if (stack.is(Items.SHEARS) && entity instanceof Sheep sheep) {
			String color = sheep.getColor().getSerializedName();
			Quests.progress(player, QuestTask.Type.SHEAR, task -> task.targets().contains(color), 1);
		}
	}
}
