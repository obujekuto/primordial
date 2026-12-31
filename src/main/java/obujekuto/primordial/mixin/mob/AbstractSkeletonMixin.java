package obujekuto.primordial.mixin.mob;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some Skeletons spawn with an iron sword instead of the bow, as some zombies do. Vanilla makes them fight with it. */
@Mixin(AbstractSkeleton.class)
public class AbstractSkeletonMixin {
	@Inject(method = "populateDefaultEquipmentSlots", at = @At("TAIL"))
	private void primordial$sword(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		if (self.getType() == EntityTypes.SKELETON && random.nextDouble() < PrimordialConfig.get().world().skeletonSwordChance()) {
			self.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		}
	}
}
