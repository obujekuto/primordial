package obujekuto.primordial.mixin.mob;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Creeper.class)
public interface CreeperAccessor {
	/** Whether the creeper is charged, as lightning makes it. */
	@Accessor("DATA_IS_POWERED")
	static EntityDataAccessor<Boolean> primordial$poweredData() {
		throw new AssertionError();
	}
}
