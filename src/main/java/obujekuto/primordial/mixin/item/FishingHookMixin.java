package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import net.minecraft.world.phys.Vec3;

/** Bountiful and Reeling rods. */
@Mixin(FishingHook.class)
public class FishingHookMixin {
	@ModifyArg(method = "pullEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 primordial$reeling(Vec3 pull) {
		return ItemEffects.reeling(pull, ((FishingHook) (Object) this).getOwner());
	}

	@ModifyExpressionValue(method = "retrieve", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<ItemStack> primordial$bountiful(ObjectArrayList<ItemStack> catches, @Local(argsOnly = true) ItemStack rod) {
		ItemEffects.extraCatch(catches, rod, ((FishingHook) (Object) this).getRandom());
		return catches;
	}
}
