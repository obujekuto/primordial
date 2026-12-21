package obujekuto.primordial.mixin.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import obujekuto.primordial.item.ToolEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tilling hoes till around the block. */
@Mixin(Item.class)
public class TillingMixin {
	@Inject(method = "useOn", at = @At("RETURN"))
	private void primordial$tilling(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (cir.getReturnValue().consumesAction()) {
			ToolEffects.till(context);
		}
	}
}
