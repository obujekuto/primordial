package obujekuto.primordial.mixin.mob;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.mob.MobRarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Wolf.class)
public abstract class WolfMixin extends TamableAnimal {
	/** How long a dog must go unhurt before it heals on its own. */
	@Unique
	private static final int HEAL_DELAY_TICKS = 200;
	@Unique
	private long primordial$lastHurt;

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

	/** Before the vanilla method, which makes a sitting dog stand up. */
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void primordial$spareDog(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
		var config = PrimordialConfig.get().world();
		if (isTame() && (!config.ownersHurtDogs() && source.getEntity() != null && source.getEntity() == getOwner()
				|| !config.plantsHurtDogs() && (source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)))) {
			cir.setReturnValue(false);
			return;
		}
		primordial$lastHurt = level.getGameTime();
	}

	/** Broken wolf armor takes no more hits; it stays on the wolf instead of disappearing. */
	@ModifyReturnValue(method = "canArmorAbsorb", at = @At("RETURN"))
	private boolean primordial$brokenArmor(boolean absorbs) {
		return absorbs && !getBodyArmorItem().isBroken();
	}

	/** Wolf armor takes hits whole, so its armor points and protections save its durability instead of the wolf's health. */
	@ModifyVariable(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/wolf/Wolf;getBodyArmorItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 0), argsOnly = true)
	private float primordial$softerOnArmor(float damage, ServerLevel level, DamageSource source) {
		if (!PrimordialConfig.get().world().wolfArmorSoftensHits()) {
			return damage;
		}
		if (!source.is(DamageTypeTags.BYPASSES_ARMOR)) {
			damage = CombatRules.getDamageAfterAbsorb(this, damage, source, getArmorValue(), (float) getAttributeValue(Attributes.ARMOR_TOUGHNESS));
		}
		return getDamageAfterMagicAbsorb(source, ItemEffects.meleeProtection(damage, this, source));
	}

	/**
	 * Once a second: a dog heals out of a fight, and one that follows its owner keeps its chunk loaded, as an ender
	 * pearl does, so vanilla can teleport it to them however far they went. Vanilla never crosses dimensions, so that
	 * happens here once the owner stands on the ground.
	 */
	@Inject(method = "tick", at = @At("TAIL"))
	private void primordial$companion(CallbackInfo ci) {
		if (!(level() instanceof ServerLevel level) || tickCount % 20 != 0 || !isTame() || !isAlive()) {
			return;
		}
		var config = PrimordialConfig.get().world();
		if (config.dogHealMinutes() > 0 && level.getGameTime() - primordial$lastHurt >= HEAL_DELAY_TICKS && getHealth() < getMaxHealth()) {
			heal((float) (getMaxHealth() / (config.dogHealMinutes() * 60)));
		}
		if (!config.dogsKeepUp() || !(getOwner() instanceof ServerPlayer owner) || unableToMoveToOwner()) {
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
