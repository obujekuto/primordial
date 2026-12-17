package obujekuto.primordial.mixin.loot;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.level.Level;
import obujekuto.primordial.loot.Trades;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A villager's offers outlast losing its job: taking the same job again brings them back instead of a new roll. */
@Mixin(Villager.class)
public abstract class VillagerMixin extends AbstractVillager {
	protected VillagerMixin(EntityType<? extends AbstractVillager> type, Level level) {
		super(type, level);
	}

	@Inject(method = "setVillagerData", at = @At("HEAD"))
	private void primordial$keepOffers(VillagerData data, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		if (self.level() instanceof ServerLevel && !self.getVillagerData().profession().equals(data.profession())) {
			Trades.keep(self, self.getVillagerData().profession(), offers);
		}
	}

	@Inject(method = "setVillagerData", at = @At("TAIL"))
	private void primordial$restoreOffers(VillagerData data, CallbackInfo ci) {
		Villager self = (Villager) (Object) this;
		if (offers == null && self.level() instanceof ServerLevel) {
			offers = Trades.restore(self, data.profession());
		}
	}
}
