package obujekuto.primordial.mixin.enchanting;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

/**
 * Anvil rules: no result has more than {@code max_enchantments} enchantments; with {@code anvil_free_repairs} a repair
 * that adds no enchantments costs no levels and adds no prior-work penalty; with {@code anvil_never_too_expensive} a
 * cost above 40 is capped at 40. A vanilla client writes "Too Expensive!" at 40 instead of the cost, but the item can be taken.
 */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
	private static final int MAX_COST = 40;

	@Shadow
	@Final
	private DataSlot cost;

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$repairedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		Advancements.repaired(player, List.of(((AnvilMenu) (Object) this).getSlot(0).getItem()), taken);
	}

	/** Vanilla empties the result at a cost of 40; the cost is capped at the end instead. */
	@ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 2))
	private int primordial$keepExpensiveResults(int tooExpensive) {
		return PrimordialConfig.get().world().anvilNeverTooExpensive() ? Integer.MAX_VALUE : tooExpensive;
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void primordial$anvilRules(CallbackInfo ci) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		ItemStack left = self.getSlot(0).getItem();
		ItemStack result = self.getSlot(2).getItem();
		if (result.isEmpty()) {
			return;
		}
		var config = PrimordialConfig.get();
		if (ItemModifiers.enchantmentCount(result) > config.enchanting().maxEnchantments()) {
			self.getSlot(2).set(ItemStack.EMPTY);
			cost.set(0);
			return;
		}
		boolean repair = result.getDamageValue() < left.getDamageValue()
				&& EnchantmentHelper.getEnchantmentsForCrafting(result).equals(EnchantmentHelper.getEnchantmentsForCrafting(left));
		if (repair && config.world().anvilFreeRepairs()) {
			result.set(DataComponents.REPAIR_COST, left.getOrDefault(DataComponents.REPAIR_COST, 0));
			// a rename on top still costs its vanilla level
			cost.set(Objects.equals(result.get(DataComponents.CUSTOM_NAME), left.get(DataComponents.CUSTOM_NAME)) ? 0 : 1);
		}
		if (cost.get() > MAX_COST && config.world().anvilNeverTooExpensive()) {
			cost.set(MAX_COST);
		}
	}

	/** Vanilla refuses a result that costs nothing; a free repair has one. */
	@ModifyReturnValue(method = "mayPickup", at = @At("RETURN"))
	private boolean primordial$freeRepairs(boolean original, Player player, boolean hasStack) {
		return original || cost.get() == 0 && !((AnvilMenu) (Object) this).getSlot(2).getItem().isEmpty();
	}
}
