package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.VillagerTrade;
import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.loot.Trades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerTrade.class)
public class VillagerTradeMixin {
	@ModifyReturnValue(method = "getOffer", at = @At("RETURN"))
	private MerchantOffer primordial$nuggetEconomy(MerchantOffer offer) {
		return offer == null ? null : Trades.cap(NuggetEconomy.adjust(offer));
	}
}
