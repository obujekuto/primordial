package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import obujekuto.primordial.item.BrokenItems;
import obujekuto.primordial.item.GearStats;
import obujekuto.primordial.item.ItemModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	@Unique
	private boolean primordial$seen;

	/** Items at 0 durability stay instead of being destroyed. */
	@WrapOperation(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z"))
	private boolean primordial$neverDestroy(ItemStack stack, Operation<Boolean> original) {
		return false;
	}

	@Inject(method = "setDamageValue", at = @At("TAIL"))
	private void primordial$updateBroken(int damage, CallbackInfo ci) {
		BrokenItems.update((ItemStack) (Object) this);
	}

	/**
	 * Gear and enchanted books get vanilla enchantments swapped for Primordial's, and their rarity, lore and attributes
	 * redrawn, when a stack first shows up in an inventory and then once a second; enchanting and anvils make new
	 * stacks, commands change them in place.
	 */
	@Inject(method = "inventoryTick", at = @At("HEAD"))
	private void primordial$redraw(Level level, Entity entity, EquipmentSlot slot, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (level.isClientSide()) {
			return;
		}
		obujekuto.primordial.quest.Quests.tick(self, entity);
		if (!primordial$seen || (level.getGameTime() + System.identityHashCode(self)) % 20 == 0) {
			primordial$seen = true;
			obujekuto.primordial.item.VanillaRanks.convert(self, level.registryAccess());
			ItemModifiers.refresh(self);
			obujekuto.primordial.loot.DiamondNuggets.refresh(self);
			GearStats.apply(self);
			obujekuto.primordial.item.ShieldEffects.apply(self);
		}
	}
}
