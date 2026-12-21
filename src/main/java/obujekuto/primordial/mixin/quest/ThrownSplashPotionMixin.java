package obujekuto.primordial.mixin.quest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Splash quests: each mob the thrower's potion reaches counts, picked the same way the splash picks them. */
@Mixin(ThrownSplashPotion.class)
public class ThrownSplashPotionMixin {
	@Inject(method = "onHitAsPotion", at = @At("HEAD"))
	private void primordial$splashQuests(ServerLevel level, ItemStack potionItem, HitResult hitResult, CallbackInfo ci) {
		ThrownSplashPotion self = (ThrownSplashPotion) (Object) this;
		if (!(self.getOwner() instanceof ServerPlayer player)) {
			return;
		}
		PotionContents contents = potionItem.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		java.util.Set<String> effects = new java.util.HashSet<>();
		contents.getAllEffects().forEach(effect -> effects.add(effect.getEffect().getRegisteredName()));
		AABB potionAabb = self.getBoundingBox().move(hitResult.getLocation().subtract(self.position()));
		float margin = ProjectileUtil.computeMargin(self);
		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, potionAabb.inflate(4.0, 2.0, 4.0))) {
			if (entity.isAffectedByPotions() && potionAabb.distanceToSqr(entity.getBoundingBox().inflate(margin)) < 16.0) {
				String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
				Quests.progress(player, QuestTask.Type.SPLASH, task -> task.with().equals(id) && task.targets().stream().anyMatch(effects::contains), 1);
			}
		}
	}
}
