package obujekuto.primordial.mixin.player;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.advancement.Advancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerAdvancements.class)
public class PlayerAdvancementsMixin {
	@Shadow
	private ServerPlayer player;

	/** Completing a Primordial advancement sends its tip in chat. */
	@ModifyReturnValue(method = "award", at = @At("RETURN"))
	private boolean primordial$tip(boolean awarded, @Local(argsOnly = true) AdvancementHolder advancement) {
		if (awarded && ((PlayerAdvancements) (Object) this).getOrStartProgress(advancement).isDone()) {
			Advancements.tip(advancement).ifPresent(tip -> player.sendSystemMessage(tip));
		}
		return awarded;
	}
}
