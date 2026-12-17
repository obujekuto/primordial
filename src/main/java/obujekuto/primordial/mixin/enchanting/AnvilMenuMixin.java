package obujekuto.primordial.mixin.enchanting;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.item.ItemModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.advancement.Advancements;

/** No anvil result has more than max_enchantments enchantments. */
@Mixin(AnvilMenu.class)
public class AnvilMenuMixin {
	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$repairedAdvancement(Player player, ItemStack taken, CallbackInfo ci) {
		Advancements.repaired(player, java.util.List.of(((AnvilMenu) (Object) this).getSlot(0).getItem()), taken);
	}

	@Inject(method = "createResult", at = @At("TAIL"))
	private void primordial$enchantmentLimit(CallbackInfo ci) {
		AnvilMenu self = (AnvilMenu) (Object) this;
		if (ItemModifiers.enchantmentCount(self.getSlot(2).getItem()) > PrimordialConfig.get().enchanting().maxEnchantments()) {
			self.getSlot(2).set(ItemStack.EMPTY);
		}
	}
}
