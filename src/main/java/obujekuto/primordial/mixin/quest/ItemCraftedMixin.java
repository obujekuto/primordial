package obujekuto.primordial.mixin.quest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quests for items taken from a crafting result: craft (and dye, when the result comes out dyed) from a crafting
 * grid, stonecut from a stonecutter, smith (netherite upgrade) and trim from a smithing table.
 */
@Mixin(ItemStack.class)
public class ItemCraftedMixin {
	@Inject(method = "onCraftedBy", at = @At("HEAD"))
	private void primordial$quest(Player player, int amount, CallbackInfo ci) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		ItemStack result = (ItemStack) (Object) this;
		switch (player.containerMenu) {
			case CraftingMenu ignored -> crafted(serverPlayer, result, amount);
			case InventoryMenu ignored -> crafted(serverPlayer, result, amount);
			case StonecutterMenu ignored -> Quests.progress(serverPlayer, QuestTask.Type.STONECUT, task -> task.has(result), amount);
			case SmithingMenu menu -> {
				ItemStack template = menu.getSlot(0).getItem();
				if (template.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)) {
					Quests.progress(serverPlayer, QuestTask.Type.SMITH, task -> task.has(result), 1);
				} else if (!template.isEmpty() && result.has(DataComponents.TRIM)) {
					Quests.progress(serverPlayer, QuestTask.Type.TRIM, task -> task.has(result), 1);
				}
			}
			default -> {
			}
		}
	}

	private static void crafted(ServerPlayer player, ItemStack result, int amount) {
		Quests.progress(player, QuestTask.Type.CRAFT, task -> task.has(result), amount);
		if (result.has(DataComponents.DYED_COLOR)) {
			Quests.progress(player, QuestTask.Type.DYE, task -> task.has(result), 1);
		}
	}
}
