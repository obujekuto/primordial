package obujekuto.primordial.mixin.item;

import java.util.function.BiConsumer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enchantment attributes apply only in the item's own slot: worn gear where it's worn, shields in either hand, the
 * rest in the main hand. Primordial enchantments list every slot they can roll on, so without this a chestplate
 * would show "When on Feet" bonuses and give them while held.
 */
@Mixin(EnchantmentHelper.class)
public class EnchantmentSlotMixin {
	@Unique
	private static EquipmentSlotGroup primordial$ownGroup(ItemStack stack) {
		Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
		if (equippable != null) {
			return EquipmentSlotGroup.bySlot(equippable.slot());
		}
		return stack.is(Items.SHIELD) ? EquipmentSlotGroup.HAND : EquipmentSlotGroup.MAINHAND;
	}

	@Inject(method = "forEachModifier(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V",
			at = @At("HEAD"), cancellable = true)
	private static void primordial$ownGroupOnly(ItemStack stack, EquipmentSlotGroup group, BiConsumer<Holder<Attribute>, AttributeModifier> consumer, CallbackInfo ci) {
		if (group != primordial$ownGroup(stack)) {
			ci.cancel();
		}
	}

	@Inject(method = "forEachModifier(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V",
			at = @At("HEAD"), cancellable = true)
	private static void primordial$ownSlotOnly(ItemStack stack, EquipmentSlot slot, BiConsumer<Holder<Attribute>, AttributeModifier> consumer, CallbackInfo ci) {
		if (!primordial$ownGroup(stack).test(slot)) {
			ci.cancel();
		}
	}
}
