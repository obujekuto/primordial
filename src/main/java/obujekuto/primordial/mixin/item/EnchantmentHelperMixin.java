package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantments on Broken items do nothing: no protection, no extra damage, no on-hit or worn effects. */
@Mixin(EnchantmentHelper.class)
public class EnchantmentHelperMixin {
	@WrapOperation(method = "runIterationOnEquipment", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack primordial$skipBrokenEquipment(LivingEntity owner, EquipmentSlot slot, Operation<ItemStack> original) {
		ItemStack stack = original.call(owner, slot);
		return stack.isBroken() ? ItemStack.EMPTY : stack;
	}

	@ModifyVariable(method = "doPostAttackEffectsWithItemSourceOnBreak", at = @At("HEAD"), argsOnly = true)
	private static ItemStack primordial$skipBrokenWeapon(ItemStack weapon) {
		return weapon != null && weapon.isBroken() ? ItemStack.EMPTY : weapon;
	}

	@Inject(method = "modifyDamage", at = @At("HEAD"), cancellable = true)
	private static void primordial$noBrokenDamage(ServerLevel level, ItemStack weapon, Entity victim, DamageSource source, float damage, CallbackInfoReturnable<Float> cir) {
		if (weapon.isBroken()) {
			cir.setReturnValue(damage);
		}
	}

	@Inject(method = "modifyKnockback", at = @At("HEAD"), cancellable = true)
	private static void primordial$noBrokenKnockback(ServerLevel level, ItemStack weapon, Entity victim, DamageSource source, float knockback, CallbackInfoReturnable<Float> cir) {
		if (weapon.isBroken()) {
			cir.setReturnValue(knockback);
		}
	}
}
