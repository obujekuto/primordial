package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import obujekuto.primordial.loot.ShardCrafting;
import net.minecraft.world.inventory.CraftingContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.loot.ShardItems;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(ResultSlot.class)
public class ResultSlotMixin {
	@Shadow
	@Final
	private CraftingContainer craftSlots;

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$shardCraftedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		Advancements.repaired(player, craftSlots.getItems(), taken);
		if (ShardItems.ofShard(taken).isPresent() && player instanceof ServerPlayer serverPlayer) {
			Advancements.grant(serverPlayer, "treasure/fragments");
		}
	}

	/**
	 * Vanilla hands the grid back as leftovers when no recipe matches it; fragments that became a shard (with or
	 * without a matching vanilla recipe) are used up instead.
	 */
	@ModifyReturnValue(method = "getRemainingItems", at = @At("RETURN"))
	private NonNullList<ItemStack> primordial$useUpFragments(NonNullList<ItemStack> remaining, @Local(argsOnly = true) CraftingInput input) {
		ItemStack crafted = ShardCrafting.craft(input.items());
		return crafted == null ? remaining : NonNullList.withSize(remaining.size(), ItemStack.EMPTY);
	}
}
