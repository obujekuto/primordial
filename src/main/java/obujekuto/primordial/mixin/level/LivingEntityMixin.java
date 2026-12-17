package obujekuto.primordial.mixin.level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.effect.MobEffectInstance;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.player.Experience;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.level.ServerLevel;
import obujekuto.primordial.core.data.HealthBeforeHit;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.GearStats;

@Mixin(LivingEntity.class)
public class LivingEntityMixin implements HealthBeforeHit {
	@Unique
	private float primordial$healthBeforeHit;

	@Override
	public float primordial$healthBeforeHit() {
		return primordial$healthBeforeHit;
	}

	@Inject(method = "hurtServer", at = @At("HEAD"))
	private void primordial$rememberHealth(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		primordial$healthBeforeHit = self.getHealth() + self.getAbsorptionAmount();
	}

	/** Armor put on any entity (mob spawn gear, pickups, commands) gets its armor.json values. */
	@Inject(method = "setItemSlot", at = @At("HEAD"))
	private void primordial$armorStats(EquipmentSlot slot, ItemStack stack, CallbackInfo ci) {
		if (!((LivingEntity) (Object) this).level().isClientSide()) {
			GearStats.apply(stack, (Object) this instanceof Player player ? player : null);
		}
	}

	/**
	 * No Fabric event can change damage, so leveled and Brutal attackers and Powerful projectiles scale it here.
	 * Reflected damage (Thorned, Spiked, Thorns) is already a share of a scaled hit, so it isn't scaled again.
	 */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float primordial$scaleDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (source.is(DamageTypes.THORNS)) {
			return amount;
		}
		amount = obujekuto.primordial.level.LevelDifference.gap(amount, self, source);
		if (source.is(Elements.ELEMENT)) {
			return Elements.resisted(amount, self, source);
		}
		float scaled = MobModifiers.scaleDamage(MobLevels.scaleDamage(amount, source), source);
		if (source.getDirectEntity() instanceof AbstractArrow arrow && arrow.getOwner() instanceof Player shooter && arrow.getWeaponItem() != null) {
			scaled = GearStats.projectileDamage(scaled, arrow.getWeaponItem(), shooter);
		}
		scaled = obujekuto.primordial.mob.MobAbilities.precise(scaled, self, source);
		scaled = Elements.resisted(scaled, self, source);
		return ItemEffects.executeDamage(BodyTemperature.scaleColdDamage(scaled, self, source), self, source);
	}

	/** Grievous: no healing above half health near a Grievous mob. */
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float primordial$grievous(float amount) {
		return obujekuto.primordial.mob.MobAbilities.grievous(amount, (LivingEntity) (Object) this);
	}

	@ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true)
	private MobEffectInstance primordial$resilient(MobEffectInstance effect) {
		return Elements.shortenEffect(ItemEffects.resilient(effect, (LivingEntity) (Object) this), (LivingEntity) (Object) this);
	}

	/** Insulation decides how well players resist freezing, not whether they wear a leather piece. */
	@ModifyReturnValue(method = "isWearingFreezeImmuneWearables", at = @At("RETURN"))
	private boolean primordial$noLeatherRule(boolean original) {
		return original && !((Object) this instanceof Player && PrimordialConfig.get().systems().temperature());
	}

	/**
	 * Mob kill XP scales with the mob's level and the level difference to the player; players drop no XP on
	 * death since they keep their level.
	 */
	@ModifyReturnValue(method = "getExperienceReward", at = @At("RETURN"))
	private int primordial$scaleExperience(int experience, @Local(argsOnly = true) Entity killer) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self instanceof Player) {
			return 0;
		}
		Player player = killer instanceof Player killerPlayer ? killerPlayer : self.getLastHurtByPlayer();
		return MobLevels.scaleExperience(experience, self, player);
	}

	/**
	 * Kill XP goes straight to each player who helped kill the mob, each getting the XP for their own level, instead
	 * of orbs anyone could pick up. Mobs nobody helped with drop orbs as usual.
	 */
	@WrapOperation(method = "dropExperience", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"))
	private void primordial$awardContributors(ServerLevel level, Vec3 pos, int amount, Operation<Void> original) {
		LivingEntity self = (LivingEntity) (Object) this;
		List<ServerPlayer> contributors = KillRules.contributors(self);
		if (contributors.isEmpty()) {
			original.call(level, pos, amount);
			return;
		}
		boolean overhunted = KillRules.fatigueMultiplier(self) < 1;
		for (ServerPlayer player : contributors) {
			Experience.award(player, self.getExperienceReward(level, player));
			if (overhunted) {
				obujekuto.primordial.player.Tips.oncePerSession(player, "overhunted", net.minecraft.network.chat.Component.literal("This area is overhunted"));
			}
		}
	}

	/** Vanilla logs every named mob's death; leveled mobs are named only for their nameplate. */
	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
	private boolean primordial$skipNamedDeathLog(LivingEntity entity, Operation<Boolean> original) {
		return original.call(entity) && !entity.hasAttached(PrimordialData.MOB);
	}
}
