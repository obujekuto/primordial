package obujekuto.primordial.mixin.enchanting;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Sealing;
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
 * Anvil rules: vanilla makes the result, the price is Primordial's. Only ranks an item gains cost levels, there is no
 * prior-work penalty, no result has more than {@code max_enchantments} enchantments, {@code anvil_free_repairs} makes
 * repairs free, sealed items gain no enchantments and pass none on, and {@code anvil_never_too_expensive} caps the cost at 39, the most a vanilla client shows without
 * "Too expensive!".
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
	private static final int CLIENT_MAX_COST = 39;
	/** Ranks up to vanilla's best all cost the same to make. */
	private static final int LOW_RANKS = 5;
	/** What vanilla charges for repairing an item with another one. */
	private static final int VANILLA_COMBINED_REPAIR = 2;

	@Shadow
	@Final
	private DataSlot cost;

	@Shadow
	private int repairItemCountCost;

	private AnvilMenuMixin() {
		super(null, 0, null, null, null);
	}

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$repairedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		Advancements.repaired(player, List.of(((AnvilMenu) (Object) this).getSlot(0).getItem()), taken);
	}

	/** Vanilla empties the result when its own price reaches 40; the rules below decide that by theirs. */
	@ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 2))
	private int primordial$keepExpensiveResults(int tooExpensive) {
		return Integer.MAX_VALUE;
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void primordial$anvilRules(CallbackInfo ci) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		ItemStack left = self.getSlot(0).getItem();
		ItemStack result = self.getSlot(2).getItem();
		if (!result.isEmpty()) {
			var config = PrimordialConfig.get();
			var before = EnchantmentHelper.getEnchantmentsForCrafting(left);
			var added = EnchantmentHelper.getEnchantmentsForCrafting(self.getSlot(1).getItem());
			var after = EnchantmentHelper.getEnchantmentsForCrafting(result);
			int price = 0;
			for (var entry : after.entrySet()) {
				int rank = entry.getIntValue();
				int old = before.getLevel(entry.getKey());
				if (rank == old) {
					continue;
				}
				if (old == added.getLevel(entry.getKey())) {
					price += rank <= LOW_RANKS ? config.enchanting().anvilCombineLevels() : (rank - LOW_RANKS) * config.enchanting().anvilHighRankLevels();
				} else if (!left.is(Items.ENCHANTED_BOOK)) {
					price += (rank - old) * config.enchanting().anvilMoveLevels();
				}
			}
			boolean repaired = result.getDamageValue() < left.getDamageValue();
			if (repaired && !config.world().anvilFreeRepairs()) {
				price += repairItemCountCost > 0 ? repairItemCountCost : VANILLA_COMBINED_REPAIR;
			}
			boolean renamed = !Objects.equals(result.get(DataComponents.CUSTOM_NAME), left.get(DataComponents.CUSTOM_NAME));
			if (renamed) {
				price++;
			}
			if (price > CLIENT_MAX_COST && config.world().anvilNeverTooExpensive()) {
				price = CLIENT_MAX_COST;
			}
			result.set(DataComponents.REPAIR_COST, 0);
			cost.set(price);
			// a result that changes nothing would only eat the second item
			if (price > CLIENT_MAX_COST || !repaired && !renamed && after.equals(before)
					|| Sealing.isSealed(self.getSlot(1).getItem()) || Sealing.isSealed(left) && !after.equals(before)
					|| ItemModifiers.enchantmentCount(result) > config.enchanting().maxEnchantments()) {
				self.getSlot(2).set(ItemStack.EMPTY);
				cost.set(0);
			}
		}
		// the client works out vanilla's price by itself, and vanilla only sends ours when it differs from the last one sent
		if (player instanceof ServerPlayer serverPlayer) {
			serverPlayer.connection.send(new ClientboundContainerSetDataPacket(self.containerId, 0, cost.get()));
		}
	}

	/** Vanilla refuses a result that costs nothing; free repairs and book merges have one. */
	@ModifyReturnValue(method = "mayPickup", at = @At("RETURN"))
	private boolean primordial$freeRepairs(boolean original, Player player, boolean hasStack) {
		return original || cost.get() == 0 && !((AnvilMenu) (Object) this).getSlot(2).getItem().isEmpty();
	}
}
