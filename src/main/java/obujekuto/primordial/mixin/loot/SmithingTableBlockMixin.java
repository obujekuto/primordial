package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.SmithingTableBlock;
import obujekuto.primordial.loot.NuggetEconomy;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla's title is "Upgrade Gear", and its template says the netherite upgrade takes an ingot. A client gives the
 * title 132 pixels before it leaves the window; this takes 124.
 */
@Mixin(SmithingTableBlock.class)
public class SmithingTableBlockMixin {
	@ModifyExpressionValue(method = "getMenuProvider", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
			target = "Lnet/minecraft/world/level/block/SmithingTableBlock;CONTAINER_TITLE:Lnet/minecraft/network/chat/Component;"))
	private Component primordial$title(Component vanilla) {
		return NuggetEconomy.active() ? Component.literal("Upgrade: Netherite Block") : vanilla;
	}
}
