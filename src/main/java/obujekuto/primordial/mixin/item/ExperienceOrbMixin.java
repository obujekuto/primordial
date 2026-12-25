package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ExperienceOrb.class)
public class ExperienceOrbMixin {
	/** XP the player's own Mending gear doesn't need repairs their dogs' Mending armor. */
	@ModifyExpressionValue(method = "playerTouch", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;repairPlayerItems(Lnet/minecraft/server/level/ServerPlayer;I)I"))
	private int primordial$mendDogs(int xp, @Local(argsOnly = true) Player player) {
		if (xp <= 0 || !PrimordialConfig.get().world().dogArmorMending()) {
			return xp;
		}
		for (Wolf wolf : player.level().getEntitiesOfClass(Wolf.class, player.getBoundingBox().inflate(16), wolf -> wolf.isOwnedBy(player))) {
			ItemStack armor = wolf.getBodyArmorItem();
			int possible = armor.isDamaged() && xp > 0 ? EnchantmentHelper.modifyDurabilityToRepairFromXp(((ServerPlayer) player).level(), armor, xp) : 0;
			int repair = Math.min(possible, armor.getDamageValue());
			if (repair > 0) {
				armor.setDamageValue(armor.getDamageValue() - repair);
				xp -= repair * xp / possible;
			}
		}
		return xp;
	}
}
