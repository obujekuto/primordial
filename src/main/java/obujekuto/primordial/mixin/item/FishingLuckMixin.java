package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Luck of the Sea's rank is a level of luck and a chance of one more. */
@Mixin(FishingRodItem.class)
public class FishingLuckMixin {
	@ModifyExpressionValue(method = "use", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getFishingLuckBonus(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;)I"))
	private int primordial$luck(int luck, @Local(argsOnly = true) Level level, @Local(argsOnly = true) Player player) {
		return VanillaRanks.fishingLuck(luck, player.getItemInHand(player.getUsedItemHand()), level.getRandom());
	}
}
