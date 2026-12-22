package obujekuto.primordial.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.UseEffects;

/** Marching, Ready and Wide shields: written into the shield's vanilla components, so vanilla clients follow them too. */
public final class ShieldEffects {
	private ShieldEffects() {
	}

	public static void apply(ItemStack stack) {
		if (!stack.is(Items.SHIELD)) {
			return;
		}
		BlocksAttacks blocks = stack.getPrototype().get(DataComponents.BLOCKS_ATTACKS);
		double wide = ItemEffects.value(stack, "wide");
		stack.set(DataComponents.BLOCKS_ATTACKS, new BlocksAttacks((float) (blocks.blockDelaySeconds() * (1 - ItemEffects.value(stack, "ready"))),
				blocks.disableCooldownScale(), blocks.damageReductions().stream().map(reduction -> new BlocksAttacks.DamageReduction(
						(float) (reduction.horizontalBlockingAngle() + wide), reduction.type(), reduction.base(), reduction.factor())).toList(),
				blocks.itemDamage(), blocks.bypassedBy(), blocks.blockSound(), blocks.disableSound()));
		UseEffects use = stack.getPrototype().getOrDefault(DataComponents.USE_EFFECTS, UseEffects.DEFAULT);
		stack.set(DataComponents.USE_EFFECTS, new UseEffects(use.canSprint(), use.interactVibrations(),
				(float) (use.speedMultiplier() * (1 + ItemEffects.value(stack, "marching")))));
	}
}
