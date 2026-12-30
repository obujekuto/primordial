package obujekuto.primordial.mixin.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.Surefooted;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SweetBerryBushBlock.class)
public class SweetBerryBushBlockMixin {
	/** Berry bushes still slow players and mobs, but only hurt them with {@code berry_bushes_hurt}, and players less often in Surefooted boots. */
	@WrapOperation(method = "entityInside", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean primordial$harmless(Entity entity, ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
		return PrimordialConfig.get().world().berryBushesHurt()
				&& !(entity instanceof Player player && level.getRandom().nextDouble() < Surefooted.value(player))
				&& original.call(entity, level, source, amount);
	}
}
