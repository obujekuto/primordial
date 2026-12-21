package obujekuto.primordial.mixin.loot;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With {@code ore_nuggets} the netherite upgrade takes a netherite block instead of an ingot (both match the recipe's
 * tag), keeping its cost in step with nine-times-dearer ingots.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
	private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void primordial$netheriteBlock(CallbackInfo ci) {
		if (inputSlots.getItem(0).is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)
				&& inputSlots.getItem(2).is(PrimordialConfig.get().loot().oreNuggets() ? Items.NETHERITE_INGOT : Items.NETHERITE_BLOCK)) {
			resultSlots.setItem(0, ItemStack.EMPTY);
			ci.cancel();
		}
	}
}
