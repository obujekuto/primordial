package obujekuto.primordial.mixin.item;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.enchanting.Disenchanting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The grindstone takes one item and removes one enchantment, see {@link Disenchanting}. Broken items need a repair first. */
@Mixin(GrindstoneMenu.class)
public class GrindstoneMenuMixin {
	@Unique
	private Player primordial$player;

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
	private void primordial$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
		primordial$player = inventory.player;
	}

	@Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
	private void primordial$removeOneEnchantment(ItemStack top, ItemStack bottom, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack item = top.isEmpty() ? bottom : top;
		boolean one = top.isEmpty() != bottom.isEmpty() && item.getCount() == 1 && !item.isBroken();
		cir.setReturnValue(one ? Disenchanting.result(item, !top.isEmpty(), primordial$player.registryAccess()) : ItemStack.EMPTY);
	}
}
