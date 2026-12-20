package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Nimble bows reach full draw sooner. */
@Mixin(BowItem.class)
public class BowMixin {
	@ModifyArg(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
	private int primordial$nimble(int ticksHeld, @Local(argsOnly = true) ItemStack bow) {
		return ItemEffects.nimble(ticksHeld, bow);
	}
}
