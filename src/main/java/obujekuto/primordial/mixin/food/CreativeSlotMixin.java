package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.food.FoodTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Creative clients make their own stacks: food they were shown comes back plain, and food from the creative menu gets its tooltip. */
@Mixin(ServerGamePacketListenerImpl.class)
public class CreativeSlotMixin {
	@WrapOperation(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;itemStack()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack primordial$plainFood(ServerboundSetCreativeModeSlotPacket packet, Operation<ItemStack> original, @Share("shown") LocalBooleanRef shown) {
		ItemStack stack = original.call(packet);
		shown.set(FoodTooltip.strip(stack));
		return stack;
	}

	/** An empty remote slot makes the broadcast right after this send the food back with its tooltip. */
	@WrapOperation(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/InventoryMenu;setRemoteSlot(ILnet/minecraft/world/item/ItemStack;)V"))
	private void primordial$sendTooltip(InventoryMenu menu, int slot, ItemStack stack, Operation<Void> original, @Share("shown") LocalBooleanRef shown) {
		boolean missing = !shown.get() && FoodTooltip.shown(stack) != stack;
		original.call(menu, slot, missing ? ItemStack.EMPTY : stack);
	}
}
