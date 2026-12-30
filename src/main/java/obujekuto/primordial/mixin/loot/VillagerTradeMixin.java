package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.item.trading.VillagerTrade;
import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.loot.Trades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerTrade.class)
public class VillagerTradeMixin {
	/** New offers get the nugget economy, Primordial's enchantments in place of vanilla's, and capped ranks. */
	@ModifyReturnValue(method = "getOffer", at = @At("RETURN"))
	private MerchantOffer primordial$nuggetEconomy(MerchantOffer offer, LootContext context) {
		if (offer == null) {
			return null;
		}
		obujekuto.primordial.item.VanillaRanks.convert(offer.getResult(), context.getLevel().registryAccess());
		obujekuto.primordial.brewing.PotionItems.refresh(offer.getResult());
		return Trades.cap(NuggetEconomy.adjust(offer));
	}
}
