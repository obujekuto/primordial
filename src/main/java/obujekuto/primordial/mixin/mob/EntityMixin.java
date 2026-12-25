package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import obujekuto.primordial.mob.MobAttacks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Illusory mobs' decoys are never saved, so none outlive a restart, and projectiles fly through them. */
@Mixin(Entity.class)
public class EntityMixin {
	@ModifyReturnValue(method = "shouldBeSaved", at = @At("RETURN"))
	private boolean primordial$decoysNotSaved(boolean saved) {
		return saved && !MobAttacks.isDecoy((Entity) (Object) this);
	}

	@ModifyReturnValue(method = "canBeHitByProjectile", at = @At("RETURN"))
	private boolean primordial$throughDecoys(boolean hit) {
		return hit && !MobAttacks.isDecoy((Entity) (Object) this);
	}
}
