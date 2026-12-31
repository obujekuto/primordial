package obujekuto.primordial.mixin.mob;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Some Skeletons spawn with a sword instead of the bow. Vanilla makes them fight with it. */
@Mixin(AbstractSkeleton.class)
public class AbstractSkeletonMixin {
	/** In the order of vanilla's armor for zombies and skeletons, with stone in place of chainmail. */
	@Unique
	private static final Item[] primordial$SWORDS = {Items.WOODEN_SWORD, Items.COPPER_SWORD, Items.GOLDEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD};

	@Inject(method = "populateDefaultEquipmentSlots", at = @At("TAIL"))
	private void primordial$sword(RandomSource random, DifficultyInstance difficulty, CallbackInfo ci) {
		AbstractSkeleton self = (AbstractSkeleton) (Object) this;
		if (self.getType() == EntityTypes.SKELETON && random.nextDouble() < PrimordialConfig.get().world().skeletonSwordChance()) {
			// vanilla's odds for the material of a mob's armor
			int material = random.nextInt(3);
			for (int i = 0; i < 3; i++) {
				if (random.nextFloat() < 0.1087f) {
					material++;
				}
			}
			self.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(primordial$SWORDS[material]));
		}
	}
}
