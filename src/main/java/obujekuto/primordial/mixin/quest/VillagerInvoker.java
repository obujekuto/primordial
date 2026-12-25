package obujekuto.primordial.mixin.quest;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Villager.class)
public interface VillagerInvoker {
	/** Raises the villager one level and adds that level's trades. */
	@Invoker("increaseMerchantCareer")
	void primordial$levelUp(ServerLevel level);
}
