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
import obujekuto.primordial.loot.ShardCrafting;
import obujekuto.primordial.loot.ShardItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shards are applied with the shard in the addition slot and gear in the base slot, no template. The recipe
 * primordial:apply_shard only makes vanilla clients accept them in those slots; the result comes from here, and
 * vanilla look-alike shards give nothing. With {@code ore_nuggets} the netherite upgrade takes a netherite block
 * instead of an ingot (both match the recipe's tag), keeping its cost in step with nine-times-dearer ingots.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin extends ItemCombinerMenu {
	private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
		super(type, id, inventory, access, slots);
	}

	@Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
	private void primordial$applyShard(CallbackInfo ci) {
		ItemStack template = inputSlots.getItem(0);
		ItemStack addition = inputSlots.getItem(2);
		if (template.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)
				&& addition.is(PrimordialConfig.get().loot().oreNuggets() ? Items.NETHERITE_INGOT : Items.NETHERITE_BLOCK)) {
			resultSlots.setItem(0, ItemStack.EMPTY);
			ci.cancel();
			return;
		}
		boolean ours = ShardItems.ofShard(addition).isPresent() || ShardItems.ofFragment(addition).isPresent();
		boolean lookAlike = template.isEmpty() && (addition.is(Items.PRISMARINE_SHARD) || addition.is(Items.AMETHYST_SHARD) || addition.is(Items.ECHO_SHARD));
		if (!ours && !lookAlike) {
			return;
		}
		ItemStack result = template.isEmpty() ? ShardItems.ofShard(addition).map(s -> ShardCrafting.apply(inputSlots.getItem(1), s, player.registryAccess())).orElse(ItemStack.EMPTY)
				: ItemStack.EMPTY;
		resultSlots.setItem(0, result);
		ci.cancel();
	}
}
