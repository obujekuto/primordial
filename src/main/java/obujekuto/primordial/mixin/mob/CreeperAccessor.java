package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
	@Accessor("explosionRadius")
	void primordial$setExplosionRadius(int radius);

	@Accessor("maxSwell")
	void primordial$setMaxSwell(int ticks);
}
