package obujekuto.primordial.mixin.player;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.temperature.BodyTemperature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The saturation doTick compares and sends to the client, so its hunger bar shakes while temperature costs hunger. */
@Mixin(ServerPlayer.class)
public class HungerShakeMixin {
	@ModifyExpressionValue(method = "doTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;getSaturationLevel()F"))
	private float primordial$shakeHungerBar(float saturation) {
		return BodyTemperature.shownSaturation((ServerPlayer) (Object) this, saturation);
	}
}
