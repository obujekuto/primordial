package obujekuto.primordial.mixin.player;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.level.Level;
import obujekuto.primordial.player.Travel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FireworkRocketItem.class)
public class FireworkRocketItemMixin {
	/** Elytra fliers can't boost with rockets: the elytra flies, it doesn't glide. */
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void primordial$noBoost(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (Travel.elytraFlier(player)) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
