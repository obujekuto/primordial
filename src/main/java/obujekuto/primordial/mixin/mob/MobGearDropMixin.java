package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.Sealing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Most enchanted gear a mob spawned with drops with Curse of Sealing. */
@Mixin(Mob.class)
public class MobGearDropMixin {
	@ModifyArg(method = "dropCustomDeathLoot", index = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Mob;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;"))
	private ItemStack primordial$seal(ItemStack gear, @Local(ordinal = 1) boolean preserved) {
		Sealing.sealDrop((Mob) (Object) this, gear, preserved);
		return gear;
	}
}
