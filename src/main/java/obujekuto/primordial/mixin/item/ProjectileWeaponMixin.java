package obujekuto.primordial.mixin.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Broken bows and crossbows can't be drawn, loaded or fired. */
@Mixin({BowItem.class, CrossbowItem.class})
public class ProjectileWeaponMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void primordial$brokenCantShoot(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
		if (player.getItemInHand(hand).isBroken()) {
			cir.setReturnValue(InteractionResult.FAIL);
		}
	}
}
