package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import obujekuto.primordial.food.Foods;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

@Mixin(FoodProperties.class)
public class FoodPropertiesMixin {
	@WrapOperation(method = "onConsume", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(Lnet/minecraft/world/food/FoodProperties;)V"))
	private void primordial$rebalance(FoodData food, FoodProperties vanilla, Operation<Void> original,
			@Local(argsOnly = true) Level level, @Local(argsOnly = true) LivingEntity user, @Local(argsOnly = true) ItemStack stack) {
		if (level.isClientSide()) {
			original.call(food, vanilla);
			return;
		}
		original.call(food, obujekuto.primordial.item.ItemEffects.hearty(Foods.of(stack.getItem(), vanilla), (Player) user));
		Foods.regen((Player) user, stack.getItem());
	}
}
