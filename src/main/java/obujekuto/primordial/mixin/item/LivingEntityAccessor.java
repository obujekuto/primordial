package obujekuto.primordial.mixin.item;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Accessor("lastHurt")
	float primordial$lastHurt();

	@Accessor("lastHurt")
	void primordial$setLastHurt(float damage);
}
