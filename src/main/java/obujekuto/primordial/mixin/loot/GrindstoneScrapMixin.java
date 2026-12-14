package obujekuto.primordial.mixin.loot;

import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.loot.Scrapping;
import obujekuto.primordial.loot.ShardItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A modified item alone in the grindstone shows its scrap fragments as the result. */
@Mixin(GrindstoneMenu.class)
public class GrindstoneScrapMixin {
	@Inject(method = "computeResult", at = @At("HEAD"), cancellable = true)
	private void primordial$scrap(ItemStack input, ItemStack additional, CallbackInfoReturnable<ItemStack> cir) {
		Scrapping.of(input, additional).or(() -> Scrapping.of(additional, input))
				.ifPresent(scrap -> cir.setReturnValue(scrap.fragments() > 0 ? ShardItems.fragment(scrap.shard(), scrap.fragments()) : ItemStack.EMPTY));
	}
}
