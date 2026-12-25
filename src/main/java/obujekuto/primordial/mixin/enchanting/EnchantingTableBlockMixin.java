package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla's client says a row costs 1 to 3 levels, so the title says what the green number is. */
@Mixin(EnchantingTableBlock.class)
public class EnchantingTableBlockMixin {
	@WrapOperation(method = "getMenuProvider", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/entity/EnchantingTableBlockEntity;getDisplayName()Lnet/minecraft/network/chat/Component;"))
	private Component primordial$priceTitle(EnchantingTableBlockEntity table, Operation<Component> original) {
		return table.hasCustomName() ? original.call(table)
				: Component.literal("Enchant (").append(Component.literal("green").withStyle(ChatFormatting.DARK_GREEN)).append(" = level cost)");
	}
}
