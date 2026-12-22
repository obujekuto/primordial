package obujekuto.primordial.mixin.mob;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.Parched;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Husks and Parched deal fire and are immune to it, as vanilla already has it for the other mobs with an element of their own. */
@Mixin({Husk.class, Parched.class})
public abstract class FireMobsMixin extends Monster {
	protected FireMobsMixin(EntityType<? extends Monster> type, Level level) {
		super(type, level);
	}

	@Override
	public boolean fireImmune() {
		return true;
	}
}
