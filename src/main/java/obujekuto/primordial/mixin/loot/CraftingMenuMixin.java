package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.loot.ShardCrafting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingMenu.class)
public class CraftingMenuMixin {
	/** Fragments combine into shards; shards and fragments never craft as their vanilla look-alikes. */
	@WrapOperation(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
	private static void primordial$shardResult(ResultContainer result, int slot, ItemStack stack, Operation<Void> original,
			@Local(argsOnly = true) CraftingContainer grid) {
		ItemStack shard = ShardCrafting.craft(grid.getItems());
		original.call(result, slot, shard == null ? stack : shard);
	}
}
