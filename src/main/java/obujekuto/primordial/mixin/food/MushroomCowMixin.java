package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.Optional;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the golden dandelion makes Saturation stew: brown mooshrooms refuse the other two flowers, whose recipes are removed. */
@Mixin(MushroomCow.class)
public class MushroomCowMixin {
	@ModifyReturnValue(method = "getEffectsFromItemStack", at = @At("RETURN"))
	private Optional<SuspiciousStewEffects> primordial$goldenOnly(Optional<SuspiciousStewEffects> effects, ItemStack flower) {
		return flower.is(Items.DANDELION) || flower.is(Items.BLUE_ORCHID) ? Optional.empty() : effects;
	}
}
