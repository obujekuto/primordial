package obujekuto.primordial.mixin.quest;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import obujekuto.primordial.quest.QuestData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Quest Books stay loose in the inventory. */
@Mixin(BundleContents.class)
public class BundleContentsMixin {
	@ModifyReturnValue(method = "canItemBeInBundle", at = @At("RETURN"))
	private static boolean primordial$noQuestBooks(boolean can, ItemStack stack) {
		return can && QuestData.get(stack).isEmpty();
	}
}
