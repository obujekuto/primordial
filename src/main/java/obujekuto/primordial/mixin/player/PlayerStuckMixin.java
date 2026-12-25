package obujekuto.primordial.mixin.player;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.item.Surefooted;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Surefooted players walk through cobwebs and berry bushes. They still break a fall. */
@Mixin(Player.class)
public class PlayerStuckMixin {
	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void primordial$surefooted(BlockState state, Vec3 speedMultiplier, CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (Surefooted.frees(self, state)) {
			self.resetFallDistance();
			ci.cancel();
		}
	}
}
