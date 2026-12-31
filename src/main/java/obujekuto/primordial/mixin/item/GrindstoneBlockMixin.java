package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.GrindstoneBlock;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla's title is "Repair & Disenchant". A client gives it 160 pixels before it leaves the window; this takes 152. */
@Mixin(GrindstoneBlock.class)
public class GrindstoneBlockMixin {
	@ModifyExpressionValue(method = "getMenuProvider", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
			target = "Lnet/minecraft/world/level/block/GrindstoneBlock;CONTAINER_TITLE:Lnet/minecraft/network/chat/Component;"))
	private Component primordial$title(Component vanilla) {
		return Component.literal("Remove top or bottom enchant");
	}
}
