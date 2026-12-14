package obujekuto.primordial.mixin.player;

import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.player.PlayerConfig;
import obujekuto.primordial.player.PlayerLevels;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerMixin {
	/** The flatter Primordial XP curve after the vanilla part. */
	@Inject(method = "getXpNeededForNextLevel", at = @At("HEAD"), cancellable = true)
	private void primordial$xpCurve(CallbackInfoReturnable<Integer> cir) {
		PlayerConfig config = PrimordialConfig.get().player();
		int level = ((Player) (Object) this).experienceLevel;
		if (level >= config.xpVanillaUntil() || level >= config.maxLevel()) {
			cir.setReturnValue(PlayerLevels.xpNeeded(level, config));
		}
	}
}
