package obujekuto.primordial.mixin.food;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CakeBlock;
import obujekuto.primordial.food.Foods;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A cake slice restores what food.json gives minecraft:cake. */
@Mixin(CakeBlock.class)
public class CakeBlockMixin {
	@WrapOperation(method = "eat", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(IF)V"))
	private static void primordial$rebalance(FoodData food, int nutrition, float saturationModifier, Operation<Void> original,
			@Local(argsOnly = true) Player player) {
		if (player.level().isClientSide()) {
			original.call(food, nutrition, saturationModifier);
			return;
		}
		FoodProperties slice = Foods.of(Items.CAKE, new FoodProperties(nutrition, nutrition * saturationModifier * 2, false));
		food.eat(slice);
		Foods.regen(player, Items.CAKE);
	}
}
