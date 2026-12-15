package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.core.data.ItemData;

/**
 * Anvils never spend levels, each 25% of material repair takes repair_materials items instead of one, and no result
 * has more than max_enchantments enchantments.
 */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$repairedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		boolean wasBroken = ItemData.get(((AnvilMenu) (Object) this).getSlot(0).getItem()).map(ItemData::broken).orElse(false);
		if (wasBroken && !ItemData.get(taken).map(ItemData::broken).orElse(false) && player instanceof ServerPlayer serverPlayer) {
			Advancements.grant(serverPlayer, "survival/repaired");
		}
	}

	@ModifyExpressionValue(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getCount()I", ordinal = 0))
	private int primordial$materialRepairsAvailable(int count) {
		return count / PrimordialConfig.get().enchanting().repairMaterials();
	}

	@WrapOperation(method = "createResult", at = @At(value = "FIELD", target = "Lnet/minecraft/world/inventory/AnvilMenu;repairItemCountCost:I", opcode = org.objectweb.asm.Opcodes.PUTFIELD, ordinal = 1))
	private void primordial$materialsUsed(AnvilMenu menu, int repairs, Operation<Void> original) {
		original.call(menu, repairs * PrimordialConfig.get().enchanting().repairMaterials());
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void primordial$enchantmentLimit(CallbackInfo ci) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		if (ItemModifiers.enchantmentCount(self.getSlot(2).getItem()) > PrimordialConfig.get().enchanting().maxEnchantments()) {
			self.getSlot(2).set(ItemStack.EMPTY);
		}
	}

	@WrapOperation(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;giveExperienceLevels(I)V"))
	private void primordial$keepLevels(Player player, int levels, Operation<Void> original) {
	}
}
