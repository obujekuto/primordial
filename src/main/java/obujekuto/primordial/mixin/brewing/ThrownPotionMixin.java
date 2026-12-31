package obujekuto.primordial.mixin.brewing;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import obujekuto.primordial.brewing.PotionItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * What splashes do for good: Silence mutes mobs and water undoes it, Invisibility hides armor stands and item frames.
 * They reach as far as a splash potion's effects.
 */
@Mixin(AbstractThrownPotion.class)
public class ThrownPotionMixin {
	@Inject(method = "onHit", at = @At("HEAD"))
	private void primordial$lastingSplash(HitResult hitResult, CallbackInfo ci) {
		if (!((Object) this instanceof ThrownSplashPotion self) || !(self.level() instanceof ServerLevel level)) {
			return;
		}
		ItemStack potion = self.getItem();
		PotionContents contents = potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		boolean silences = PotionItems.isSilence(potion);
		boolean water = contents.is(Potions.WATER);
		boolean hides = false;
		for (var effect : contents.getAllEffects()) {
			hides |= effect.is(MobEffects.INVISIBILITY);
		}
		if (!silences && !water && !hides) {
			return;
		}
		AABB splash = self.getBoundingBox().move(hitResult.getLocation().subtract(self.position()));
		float margin = ProjectileUtil.computeMargin(self);
		for (Entity entity : level.getEntities(self, splash.inflate(4, 2, 4))) {
			if (splash.distanceToSqr(entity.getBoundingBox().inflate(margin)) >= 16) {
				continue;
			}
			if (entity instanceof Mob && (silences && !entity.isSilent() || water && entity.isSilent())) {
				entity.setSilent(silences);
				level.sendParticles(silences ? ParticleTypes.SMOKE : ParticleTypes.NOTE, entity.getX(), entity.getY(1) + 0.3, entity.getZ(), 5, 0.2, 0.1, 0.2, 0);
			} else if (hides && !entity.isInvisible() && (entity instanceof ArmorStand || entity instanceof ItemFrame)) {
				entity.setInvisible(true);
				entity.addTag(PotionItems.HIDDEN_TAG);
			}
		}
	}
}
