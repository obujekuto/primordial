package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanTakeBlockGoal")
public class EndermanTakeBlockGoalMixin {
	@ModifyReturnValue(method = "canUse", at = @At("RETURN"))
	private boolean primordial$noGriefing(boolean canUse) {
		return canUse && PrimordialConfig.get().levels().endermanGriefing();
	}
}
