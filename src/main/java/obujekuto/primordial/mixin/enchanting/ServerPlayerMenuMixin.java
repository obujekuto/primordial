package obujekuto.primordial.mixin.enchanting;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Opening a container (and the player's own inventory on joining) swaps vanilla enchantments in it for Primordial's. */
@Mixin(ServerPlayer.class)
public class ServerPlayerMenuMixin {
	@Inject(method = "initMenu", at = @At("HEAD"))
	private void primordial$convertEnchantments(AbstractContainerMenu menu, CallbackInfo ci) {
		ServerPlayer self = (ServerPlayer) (Object) this;
		for (Slot slot : menu.slots) {
			if (VanillaRanks.convert(slot.getItem(), self.registryAccess())) {
				slot.setChanged();
			}
		}
	}
}
