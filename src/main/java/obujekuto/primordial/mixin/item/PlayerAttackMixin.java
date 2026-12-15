package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keen and Savage weapons. */
@Mixin(Player.class)
public class PlayerAttackMixin {
	@ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;canCriticalAttack(Lnet/minecraft/world/entity/Entity;)Z"))
	private boolean primordial$keen(boolean critical) {
		return critical || ItemEffects.keenCrit((Player) (Object) this);
	}

	@ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "floatValue=1.5"))
	private float primordial$savage(float multiplier) {
		return ItemEffects.critMultiplier(multiplier, (Player) (Object) this);
	}
}
