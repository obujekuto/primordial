package obujekuto.primordial.mixin.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import obujekuto.primordial.item.ToolEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tools with a right-click enchantment: Tilling, Trailblazing, Sowing and Torchbearing. */
@Mixin(Item.class)
public class ToolUseMixin {
	@Inject(method = "useOn", at = @At("RETURN"), cancellable = true)
	private void primordial$toolUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (cir.getReturnValue().consumesAction()) {
			ToolEffects.spreadUse(context);
		} else if (cir.getReturnValue() == InteractionResult.PASS) {
			cir.setReturnValue(ToolEffects.use(context));
		}
	}
}
