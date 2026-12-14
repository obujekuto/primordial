package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import obujekuto.primordial.loot.ShardCrafting;
import obujekuto.primordial.item.BrokenItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	/** Items at 0 durability stay instead of being destroyed. */
	@WrapOperation(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z"))
	private boolean primordial$neverDestroy(ItemStack stack, Operation<Boolean> original) {
		return false;
	}

	@Inject(method = "setDamageValue", at = @At("TAIL"))
	private void primordial$updateBroken(int damage, CallbackInfo ci) {
		BrokenItems.update((ItemStack) (Object) this);
	}

	/** A shard applied in a smithing table rolls once the item is in an inventory, so the preview can't show it. */
	@Inject(method = "inventoryTick", at = @At("HEAD"))
	private void primordial$resolvePendingShard(Level level, Entity entity, EquipmentSlot slot, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (!level.isClientSide() && self.has(DataComponents.CUSTOM_DATA)) {
			ShardCrafting.resolve(self);
		}
	}
}
