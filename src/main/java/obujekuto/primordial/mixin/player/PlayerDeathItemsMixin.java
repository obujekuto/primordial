package obujekuto.primordial.mixin.player;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.player.Ironman;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An Ironman's items are destroyed when they die, armor and offhand included, whatever keepInventory says. */
@Mixin(Player.class)
public class PlayerDeathItemsMixin {
	@Inject(method = "dropEquipment", at = @At("HEAD"), cancellable = true)
	private void primordial$ironmanLosesItems(ServerLevel level, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && Ironman.is(player)) {
			player.getInventory().clearContent();
			ci.cancel();
		}
	}
}
