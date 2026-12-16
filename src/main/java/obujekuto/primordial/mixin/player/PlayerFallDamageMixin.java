package obujekuto.primordial.mixin.player;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.player.Travel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerFallDamageMixin {
	/** May-fly skips fall damage; for an elytra flier only while actually flying. */
	@ModifyExpressionValue(method = "causeFallDamage", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z"))
	private boolean primordial$elytraFallDamage(boolean mayfly) {
		Player self = (Player) (Object) this;
		return Travel.elytraFlier(self) ? self.getAbilities().flying : mayfly;
	}
}
