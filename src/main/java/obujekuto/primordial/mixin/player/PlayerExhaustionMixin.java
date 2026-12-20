package obujekuto.primordial.mixin.player;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.temperature.BodyTemperature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Cold, Warm, Frigid and Hot players get hungrier from everything they do. */
@Mixin(Player.class)
public class PlayerExhaustionMixin {
	@ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
	private float primordial$temperatureHunger(float amount) {
		return (Object) this instanceof ServerPlayer player ? BodyTemperature.scaleExhaustion(player, amount) : amount;
	}
}
