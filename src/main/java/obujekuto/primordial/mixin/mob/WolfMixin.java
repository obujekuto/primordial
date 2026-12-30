package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobRarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Wolf.class)
public abstract class WolfMixin extends TamableAnimal {
	private WolfMixin(EntityType<? extends TamableAnimal> type, Level level) {
		super(type, level);
	}

	/** A tamed wolf loses its rarity's minimum health. */
	@Inject(method = "applyTamingSideEffects", at = @At("TAIL"))
	private void primordial$petHealth(CallbackInfo ci) {
		Wolf wolf = (Wolf) (Object) this;
		MobData data = wolf.getAttached(PrimordialData.MOB);
		if (data != null) {
			MobRarity.assign(wolf, data);
		}
	}

	/** A bite carries the enchantments of the wolf's armor. */
	@Override
	public ItemStack getWeaponItem() {
		return getBodyArmorItem();
	}

	/** Broken wolf armor takes no more hits; it stays on the wolf instead of disappearing. */
	@ModifyReturnValue(method = "canArmorAbsorb", at = @At("RETURN"))
	private boolean primordial$brokenArmor(boolean absorbs) {
		return absorbs && !getBodyArmorItem().isBroken();
	}

	/**
	 * Once a second: a dog that follows its owner keeps its chunk loaded, as an ender pearl does, so vanilla can
	 * teleport it to them however far they went. Vanilla never crosses dimensions, so that happens here once the owner
	 * stands on the ground.
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void primordial$companion(CallbackInfo ci) {
		if (!(level() instanceof ServerLevel level) || tickCount % 20 != 0 || !isTame() || !isAlive()) {
			return;
		}
		if (!PrimordialConfig.get().world().dogsKeepUp() || !(getOwner() instanceof ServerPlayer owner) || unableToMoveToOwner()) {
			return;
		}
		ServerPlayer.placeEnderPearlTicket(level, chunkPosition());
		if (owner.level() != level && owner.isAlive() && owner.onGround()) {
			Entity arrived = teleport(new TeleportTransition(owner.level(), owner.position(), Vec3.ZERO, getYRot(), getXRot(), TeleportTransition.DO_NOTHING));
			if (arrived != null) {
				// the owner may still stand in the portal
				arrived.setPortalCooldown();
			}
		}
	}
}
