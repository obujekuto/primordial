package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.mob.MobAttacks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A client that starts to see an Illusory mob among its decoys isn't told what the mob wears. */
@Mixin(ServerEntity.class)
public class ServerEntityMixin {
	@Shadow
	@Final
	private Entity entity;

	@ModifyExpressionValue(method = "sendPairingData", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack primordial$hideEquipment(ItemStack stack) {
		return MobAttacks.hidesEquipment(entity) ? ItemStack.EMPTY : stack;
	}
}
