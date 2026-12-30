package obujekuto.primordial.mixin.loot;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.item.trading.VillagerTrade;
import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.loot.Trades;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VillagerTrade.class)
public class VillagerTradeMixin {
	@Shadow
	@Final
	private TradeCost wants;

	/** Smiths' gear is rolled anew. Other new offers get the nugget economy, Primordial's enchantments in place of vanilla's, and capped ranks. */
	@ModifyReturnValue(method = "getOffer", at = @At("RETURN"))
	private MerchantOffer primordial$nuggetEconomy(MerchantOffer offer, LootContext context) {
		if (offer == null) {
			return null;
		}
		if (Trades.isSmithGear(context.getOptional(LootContextParams.THIS_ENTITY), offer)) {
			return Trades.smithGear(offer, wants.toItemCost(context, 0).count(), context.getLevel().registryAccess(), ThreadLocalRandom.current());
		}
		obujekuto.primordial.item.VanillaRanks.convert(offer.getResult(), context.getLevel().registryAccess());
		obujekuto.primordial.brewing.PotionItems.refresh(offer.getResult());
		return Trades.cap(NuggetEconomy.adjust(offer));
	}
}
