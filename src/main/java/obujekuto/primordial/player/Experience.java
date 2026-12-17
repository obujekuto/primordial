package obujekuto.primordial.player;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Kill XP given straight to a player. Mending repairs from it first, as with a vanilla orb; the rest goes to the player.
 */
public final class Experience {
	private Experience() {
	}

	public static void award(ServerPlayer player, int amount) {
		if (amount <= 0) {
			return;
		}
		int left = amount - mend(player, amount);
		if (left > 0) {
			player.giveExperiencePoints(left);
		}
	}

	/** Vanilla's orb repair: random damaged Mending items take the XP's repair worth. Returns the XP it used. */
	private static int mend(ServerPlayer player, int amount) {
		int left = amount;
		while (left > 0) {
			Optional<EnchantedItemInUse> selected = EnchantmentHelper.getRandomItemWith(EnchantmentEffectComponents.REPAIR_WITH_XP, player, ItemStack::isDamaged);
			if (selected.isEmpty()) {
				break;
			}
			ItemStack stack = selected.get().itemStack();
			int worth = EnchantmentHelper.modifyDurabilityToRepairFromXp(player.level(), stack, left);
			int repair = Math.min(worth, stack.getDamageValue());
			stack.setDamageValue(stack.getDamageValue() - repair);
			if (repair <= 0) {
				break;
			}
			left -= repair * left / worth;
		}
		return amount - left;
	}
}
