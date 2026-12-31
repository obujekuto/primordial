package obujekuto.primordial.mixin.brewing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.decoration.ArmorStand;
import obujekuto.primordial.brewing.PotionItems;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla's invisible armor stands can't be broken; those a potion made invisible can. */
@Mixin(ArmorStand.class)
public class ArmorStandMixin {
	@ModifyExpressionValue(method = "hurtServer", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/decoration/ArmorStand;invisible:Z", opcode = Opcodes.GETFIELD))
	private boolean primordial$breakable(boolean invisible) {
		return invisible && !((ArmorStand) (Object) this).entityTags().contains(PotionItems.HIDDEN_TAG);
	}
}
