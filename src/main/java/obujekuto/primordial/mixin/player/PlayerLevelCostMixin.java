package obujekuto.primordial.mixin.player;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerLevelCostMixin {
	/** Every level costs the same XP. A vanilla client's bar shows the filled share the server sends, so it stays right. */
	@ModifyReturnValue(method = "getXpNeededForNextLevel", at = @At("RETURN"))
	private int primordial$flatLevelCost(int vanilla) {
		return (Object) this instanceof ServerPlayer ? PrimordialConfig.get().player().xpPerLevel() : vanilla;
	}
}
