package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchanting costs Lapis from the config and never spends levels. The level requirement stays. */
@Mixin(EnchantmentMenu.class)
public class EnchantmentMenuMixin {
	@Shadow @Final private Container enchantSlots;
	@Shadow @Final public int[] costs;

	@Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
	private void primordial$requireLapis(Player player, int option, CallbackInfoReturnable<Boolean> cir) {
		if (option < 0 || option >= costs.length || costs[option] <= 0 || player.hasInfiniteMaterials()) {
			return;
		}
		int needed = PrimordialConfig.get().enchanting().lapis(option);
		if (enchantSlots.getItem(1).getCount() < needed) {
			player.sendOverlayMessage(Component.translatable("container.enchant.lapis.many", needed).withStyle(ChatFormatting.RED));
			cir.setReturnValue(false);
		}
	}

	@WrapOperation(method = "lambda$clickMenuButton$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onEnchantmentPerformed(Lnet/minecraft/world/item/ItemStack;I)V"))
	private void primordial$keepLevels(Player player, ItemStack stack, int levels, Operation<Void> original) {
		original.call(player, stack, 0);
	}

	@WrapOperation(method = "lambda$clickMenuButton$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
	private void primordial$consumeLapis(ItemStack lapis, int amount, LivingEntity player, Operation<Void> original) {
		original.call(lapis, PrimordialConfig.get().enchanting().lapis(amount - 1), player);
	}
}
