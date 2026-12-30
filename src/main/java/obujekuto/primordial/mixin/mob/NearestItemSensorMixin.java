package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.NearestItemSensor;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.mob.MobRarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Rare and stronger piglins don't walk to gear they won't pick up ({@link MobRarity#leavesGear}). */
@Mixin(NearestItemSensor.class)
public class NearestItemSensorMixin {
	@WrapOperation(method = "lambda$doTick$1", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;wantsToPickUp(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Z"))
	private static boolean primordial$leaveGear(Mob mob, ServerLevel level, ItemStack stack, Operation<Boolean> original) {
		return !MobRarity.leavesGear(mob, stack) && original.call(mob, level, stack);
	}
}
