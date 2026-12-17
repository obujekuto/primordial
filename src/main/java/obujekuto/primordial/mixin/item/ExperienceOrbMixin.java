package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import obujekuto.primordial.player.Experience;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Picked-up XP goes through {@link Experience#award}: Mending repairs from it there. */
@Mixin(ExperienceOrb.class)
public class ExperienceOrbMixin {
	@WrapOperation(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;repairPlayerItems(Lnet/minecraft/server/level/ServerPlayer;I)I"))
	private int primordial$award(ExperienceOrb orb, ServerPlayer player, int value, Operation<Integer> original) {
		Experience.award(player, value);
		return 0;
	}
}
