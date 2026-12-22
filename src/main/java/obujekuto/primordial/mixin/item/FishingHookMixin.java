package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.item.FishingEffects;
import obujekuto.primordial.item.ItemEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fishing rod enchantments: see {@link FishingEffects}. */
@Mixin(FishingHook.class)
public class FishingHookMixin {
	@Shadow
	private Entity hookedIn;
	/** A Grappling hook that hit a wall or ceiling stays there. */
	@Unique
	private boolean primordial$stuck;
	@Unique
	private boolean primordial$pulled;

	@Inject(method = "<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;II)V", at = @At("TAIL"))
	private void primordial$velocity(Player angler, Level level, int luck, int lureSpeed, CallbackInfo ci) {
		FishingHook self = (FishingHook) (Object) this;
		self.setDeltaMovement(self.getDeltaMovement().scale(1 + FishingEffects.value(angler, "velocity")));
	}

	@Inject(method = "tick", at = @At("TAIL"))
	private void primordial$stick(CallbackInfo ci) {
		FishingHook self = (FishingHook) (Object) this;
		if (!primordial$stuck && (self.horizontalCollision || self.verticalCollision) && hookedIn == null && !self.isInWater()
				&& FishingEffects.value(self.getOwner(), "grappling") > 0) {
			primordial$stuck = true;
			self.setDeltaMovement(Vec3.ZERO);
		}
	}

	@ModifyReturnValue(method = "getDefaultGravity", at = @At("RETURN"))
	private double primordial$noFall(double gravity) {
		return primordial$stuck ? 0 : gravity;
	}

	@Inject(method = "onHitEntity", at = @At("TAIL"))
	private void primordial$hooked(EntityHitResult hit, CallbackInfo ci) {
		FishingHook self = (FishingHook) (Object) this;
		if (!self.level().isClientSide()) {
			FishingEffects.hooked(self, hit.getEntity());
		}
	}

	/** Barbed: the bite lasts longer. */
	@ModifyExpressionValue(method = "catchingFish", at = @At(value = "INVOKE", ordinal = 0,
			target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I"))
	private int primordial$barbed(int nibble) {
		return (int) Math.round(nibble * (1 + FishingEffects.value(((FishingHook) (Object) this).getOwner(), "barbed")));
	}

	@Inject(method = "retrieve", at = @At("HEAD"))
	private void primordial$reelIn(ItemStack rod, CallbackInfoReturnable<Integer> cir) {
		FishingHook self = (FishingHook) (Object) this;
		if (self.level().isClientSide() || self.getPlayerOwner() == null) {
			return;
		}
		if (hookedIn instanceof Mob mob) {
			FishingEffects.disarm(mob, rod);
		} else if (hookedIn == null && !self.isInWater()) {
			primordial$pulled = FishingEffects.grapple(self, self.getPlayerOwner(), rod);
		}
	}

	@ModifyReturnValue(method = "retrieve", at = @At("RETURN"))
	private int primordial$grapplingWear(int wear) {
		return primordial$pulled ? FishingEffects.GRAPPLING_WEAR : wear;
	}

	/** Reeling rods pull hooked mobs harder. */
	@ModifyArg(method = "pullEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 primordial$reeling(Vec3 pull) {
		return pull.scale(1 + FishingEffects.value(((FishingHook) (Object) this).getOwner(), "reeling"));
	}

	@ModifyExpressionValue(method = "retrieve", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<ItemStack> primordial$catches(ObjectArrayList<ItemStack> catches, @Local(argsOnly = true) ItemStack rod) {
		FishingEffects.catches(catches, rod, (FishingHook) (Object) this);
		return catches;
	}

	/** Only the dropped item is cooked, so quests and statistics still count the fish. */
	@ModifyArg(method = "retrieve", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/item/ItemEntity;<init>(Lnet/minecraft/world/level/Level;DDDLnet/minecraft/world/item/ItemStack;)V"))
	private ItemStack primordial$cooked(ItemStack caught, @Local(argsOnly = true) ItemStack rod) {
		return FishingEffects.cooked(caught, rod, (ServerLevel) ((FishingHook) (Object) this).level());
	}

	@ModifyArg(method = "retrieve", index = 4, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;<init>(Lnet/minecraft/world/level/Level;DDDI)V"))
	private int primordial$enriching(int xp, @Local(argsOnly = true) ItemStack rod) {
		return ItemEffects.enriching(xp, rod, ((FishingHook) (Object) this).getRandom());
	}
}
