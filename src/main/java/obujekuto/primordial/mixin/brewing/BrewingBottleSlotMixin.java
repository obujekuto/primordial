package obujekuto.primordial.mixin.brewing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.advancement.Advancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Taking a bottle out of the stand counts as brewing it, as for vanilla's Local Brewery. */
@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
public class BrewingBottleSlotMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$advancements(Player player, ItemStack bottle, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			Advancements.brewed(serverPlayer, bottle);
		}
	}
}
