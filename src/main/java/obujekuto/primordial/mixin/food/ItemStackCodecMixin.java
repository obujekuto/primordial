package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.food.FoodTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every stack sent to a client goes through here: slots, the cursor, trades, equipment and dropped items. */
@Mixin(ItemStack.class)
public class ItemStackCodecMixin {
	@ModifyReturnValue(method = "createOptionalStreamCodec", at = @At("RETURN"))
	private static StreamCodec<RegistryFriendlyByteBuf, ItemStack> primordial$showFood(StreamCodec<RegistryFriendlyByteBuf, ItemStack> codec) {
		return StreamCodec.of((output, stack) -> codec.encode(output, FoodTooltip.shown(stack)), codec);
	}
}
