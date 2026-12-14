package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Anvils never spend levels, and each 25% of material repair takes repair_materials items instead of one. */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
	@ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getCount()I", ordinal = 0))
	private int primordial$materialRepairsAvailable(int count) {
		return count / PrimordialConfig.get().enchanting().repairMaterials();
	}

	@WrapOperation(method = "createResult", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/AnvilMenu;repairItemCountCost:I", opcode = org.objectweb.asm.Opcodes.PUTFIELD, ordinal = 1))
	private void primordial$materialsUsed(AnvilMenu menu, int repairs, Operation<Void> original) {
		original.call(menu, repairs * PrimordialConfig.get().enchanting().repairMaterials());
	}

	@WrapOperation(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;giveExperienceLevels(I)V"))
	private void primordial$keepLevels(Player player, int levels, Operation<Void> original) {
	}
}
