package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mending repairs from picked-up XP without taking it: the player's level is their XP level. */
@Mixin(ExperienceOrb.class)
public class ExperienceOrbMixin {
	@WrapOperation(method = "playerTouch", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;repairPlayerItems(Lnet/minecraft/server/level/ServerPlayer;I)I"))
	private int primordial$keepXp(ExperienceOrb orb, ServerPlayer player, int value, Operation<Integer> original) {
		original.call(orb, player, value);
		return value;
	}
}
