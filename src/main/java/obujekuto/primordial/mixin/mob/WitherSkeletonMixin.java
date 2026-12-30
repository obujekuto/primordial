package obujekuto.primordial.mixin.mob;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some Wither Skeletons spawn with a bow instead of the stone sword. Vanilla makes them shoot burning arrows with it. */
@Mixin(WitherSkeleton.class)
public class WitherSkeletonMixin {
	@Inject(method = "populateDefaultEquipmentSlots", at = @At("TAIL"))
	private void primordial$bow(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		if (random.nextDouble() < PrimordialConfig.get().world().witherSkeletonBowChance()) {
			((WitherSkeleton) (Object) this).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		}
	}
}
