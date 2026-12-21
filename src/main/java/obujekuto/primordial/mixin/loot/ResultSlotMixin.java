package obujekuto.primordial.mixin.loot;

import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.CraftingContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.advancement.Advancements;

@Mixin(ResultSlot.class)
public class ResultSlotMixin {
	@Shadow
	@Final
	private CraftingContainer craftSlots;

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$repairedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		Advancements.repaired(player, craftSlots.getItems(), taken);
	}
}
