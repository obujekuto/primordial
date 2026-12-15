package obujekuto.primordial.mixin.item;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.BlockHitResult;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flame's burn time and Channeling on lightning rods follow their rank. */
@Mixin(AbstractArrow.class)
public class ArrowMixin {
	@ModifyArg(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
	private float primordial$flameSeconds(float seconds) {
		return VanillaRanks.flameSeconds((AbstractArrow) (Object) this, seconds);
	}

	@Inject(method = "onHitBlock", at = @At("HEAD"))
	private void primordial$channelingRod(BlockHitResult hit, CallbackInfo ci) {
		if ((Object) this instanceof ThrownTrident trident) {
			VanillaRanks.tridentHitBlock(trident, hit.getBlockPos());
		}
	}
}
