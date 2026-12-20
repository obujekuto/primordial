package obujekuto.primordial.mixin.item;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.sugar.Local;

/** Sturdy shields are disabled for less time. */
@Mixin(BlocksAttacks.class)
public class ShieldDisableMixin {
	@ModifyVariable(method = "disable", at = @At("HEAD"), argsOnly = true)
	private float primordial$sturdy(float seconds, @Local(argsOnly = true) ItemStack shield) {
		return ItemEffects.sturdy(seconds, shield);
	}
}
