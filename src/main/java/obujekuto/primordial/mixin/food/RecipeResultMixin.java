package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import obujekuto.primordial.food.FoodTooltip;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Food in the recipe book. Other templates, such as a bundle's contents, stay plain because creative clients send them back. */
@Mixin(SlotDisplay.ItemStackSlotDisplay.class)
public class RecipeResultMixin {
	@ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/ItemStackTemplate;STREAM_CODEC:Lnet/minecraft/network/codec/StreamCodec;"))
	private static StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> primordial$showFood(StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> codec) {
		return StreamCodec.of((output, template) -> codec.encode(output, ItemStackTemplate.fromStack(FoodTooltip.shown(template.create()))), codec);
	}
}
