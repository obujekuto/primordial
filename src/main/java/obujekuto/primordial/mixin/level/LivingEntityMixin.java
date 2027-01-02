package obujekuto.primordial.mixin.level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.Defense;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.mob.MobAttacks;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.player.Ironman;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.server.level.ServerLevel;
import obujekuto.primordial.core.data.HealthBeforeHit;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.item.GearStats;

@Mixin(LivingEntity.class)
public class LivingEntityMixin implements HealthBeforeHit, obujekuto.primordial.brewing.LuckyDrops {
	@Unique
	private float primordial$healthBeforeHit;
	@Unique
	private int primordial$dropRolls = 1;

	@Override
	public int primordial$dropRolls() {
		return primordial$dropRolls;
	}

	/** The killer's Luck may roll a mob's drops twice, Bad Luck not at all. */
	@WrapOperation(method = "dropAllDeathLoot", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V"))
	private void primordial$luckyDrops(LivingEntity self, ServerLevel level, DamageSource source, boolean playerKilled, Operation<Void> original) {
		if (playerKilled && self instanceof Mob && self.getLastHurtByPlayer() != null) {
			primordial$dropRolls = obujekuto.primordial.brewing.LuckRolls.mobRolls(self.getLastHurtByPlayer().getLuck(), self.getRandom());
		}
		for (int roll = 0; roll < primordial$dropRolls; roll++) {
			original.call(self, level, source, playerKilled);
		}
	}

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
			GearStats.apply(stack);
		}
	}

	/**
	 * No Fabric event can change damage, so Rare and stronger, and Brutal attackers scale it here.
	 * Reflected damage (Thorned, Spiked, Thorns) is already a share of a scaled hit, so only a mark on its target adds
	 * to it. An element is a share of a hit that has the mark's bonus in it.
	 */
	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
	private float primordial$scaleDamage(float amount, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (source.is(DamageTypes.THORNS)) {
			return ItemEffects.markedDamage(amount, self);
		}
		if (source.is(Elements.ELEMENT)) {
			return Elements.resisted(amount, self, source);
		}
		if (MobAttacks.fixedDamage(source)) {
			return ItemEffects.markedDamage(amount, self);
		}
		float scaled = ItemEffects.avengingDamage(MobModifiers.scaleDamage(MobRarity.scaleDamage(amount, source), self, source), source);
		scaled = obujekuto.primordial.mob.MobAbilities.precise(scaled, self, source);
		scaled = Elements.resisted(MobModifiers.sunproof(scaled, self, source), self, source);
		return ItemEffects.markedDamage(ItemEffects.executeDamage(BodyTemperature.scaleColdDamage(scaled, self, source), self, source), self);
	}

	/** The ravager's stunned state for everyone: no AI, no steps, no jumps. */
	@ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isImmobile()Z"))
	private boolean primordial$stunned(boolean immobile) {
		return immobile || Stun.stunned((LivingEntity) (Object) this);
	}

	/** An Illusory mob among its decoys: only they show what it wears and holds. */
	@Inject(method = "updatePlayersWithNewEquipment", at = @At("HEAD"), cancellable = true)
	private void primordial$hideEquipment(ServerLevel level, java.util.List<com.mojang.datafixers.util.Pair<net.minecraft.world.entity.EquipmentSlot, net.minecraft.world.item.ItemStack>> items, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (MobAttacks.hidesEquipment(self)) {
			MobAttacks.decoyEquipment(self, level, items);
			ci.cancel();
		}
	}

	@Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z", at = @At("HEAD"))
	private void primordial$decoysSwing(net.minecraft.world.InteractionHand hand, net.minecraft.world.item.component.SwingAnimation animation, boolean self, CallbackInfoReturnable<Boolean> cir) {
		MobAttacks.decoySwing((LivingEntity) (Object) this, hand, animation);
	}

	/** Vexes a Vexing mob called and a Summoner's copies drop nothing and give no XP. */
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
	private void primordial$summonsDropNothing(ServerLevel level, DamageSource source, CallbackInfo ci) {
		if (MobAttacks.isSummon((LivingEntity) (Object) this)) {
			ci.cancel();
		}
	}

	/** Poison weakens healing. Grievous: none above half health near a Grievous mob. */
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float primordial$grievous(float amount) {
		return obujekuto.primordial.mob.MobAbilities.grievous(Elements.healing(amount, (LivingEntity) (Object) this), (LivingEntity) (Object) this);
	}

	@ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true)
	private MobEffectInstance primordial$resilient(MobEffectInstance effect) {
		return Elements.shortenEffect(effect, (LivingEntity) (Object) this);
	}

	/** Poisonproof, Witherproof and Frostproof mobs never get their element's effect. */
	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void primordial$keepEffectOff(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
		Elements.Element element = Elements.elementOf(effect.getEffect());
		if (element != null && Elements.keepsOff((LivingEntity) (Object) this, element)) {
			cir.setReturnValue(false);
		}
	}

	/** Frost brings its own slowness in place of vanilla's, which grows while something freezes. */
	@ModifyExpressionValue(method = "updateFrozenEffectMovementSpeedPenalty", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getTicksFrozen()I"))
	private int primordial$frostSlowness(int ticksFrozen) {
		return Elements.replacesFreezing((LivingEntity) (Object) this) ? 0 : ticksFrozen;
	}

	/** Fireproof mobs never catch fire. */
	@Inject(method = "igniteForTicks", at = @At("HEAD"), cancellable = true)
	private void primordial$keepFireOff(int ticks, CallbackInfo ci) {
		if (Elements.keepsOff((LivingEntity) (Object) this, Elements.Element.FIRE)) {
			ci.cancel();
		}
	}

	@Redirect(method = "getDamageAfterArmorAbsorb", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/damagesource/CombatRules;getDamageAfterAbsorb(Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/world/damagesource/DamageSource;FF)F"))
	private float primordial$defense(LivingEntity self, float damage, DamageSource source, float armor, float toughness) {
		return Defense.absorb(self, damage, source);
	}

	@ModifyReturnValue(method = "getDamageAfterArmorAbsorb", at = @At("RETURN"))
	private float primordial$afterArmor(float damage, @Local(argsOnly = true) DamageSource source) {
		LivingEntity self = (LivingEntity) (Object) this;
		return Elements.hardened(damage, self, source);
	}

	/** Shieldbreaking: a blocked hit puts the shield out of use, as an axe's does. */
	@ModifyReturnValue(method = "getSecondsToDisableBlocking", at = @At("RETURN"))
	private float primordial$shieldbreaking(float seconds) {
		return Math.max(seconds, (float) MobModifiers.value((LivingEntity) (Object) this, "shieldbreaking"));
	}

	@ModifyVariable(method = "knockback(DDDLnet/minecraft/world/damagesource/DamageSource;FZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private double primordial$protectedKnockback(double power, @Local(argsOnly = true) DamageSource source) {
		return ItemEffects.protectedKnockback(power, (LivingEntity) (Object) this, source);
	}

	/** Insulation decides how well players resist freezing, not whether they wear a leather piece. */
	@ModifyReturnValue(method = "isWearingFreezeImmuneWearables", at = @At("RETURN"))
	private boolean primordial$noLeatherRule(boolean original) {
		return original && !((Object) this instanceof Player && PrimordialConfig.get().systems().temperature());
	}

	/** Mob kill XP scales with the mob's rarity and area fatigue; Ironman players drop no XP. */
	@ModifyReturnValue(method = "getExperienceReward", at = @At("RETURN"))
	private int primordial$scaleExperience(int experience) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self instanceof ServerPlayer player) {
			return Ironman.is(player) ? 0 : experience;
		}
		return MobRarity.scaleExperience(experience, self);
	}

	/** Vanilla logs every named mob's death; mobs with a rarity are named only for their nameplate. */
	@WrapOperation(method = "die", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
	private boolean primordial$skipNamedDeathLog(LivingEntity entity, Operation<Boolean> original) {
		return original.call(entity) && !entity.hasAttached(PrimordialData.MOB);
	}
}
