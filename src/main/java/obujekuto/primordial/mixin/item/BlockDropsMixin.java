package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemInstance;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.item.VanillaRanks;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Smelting tools, and those that find things, change what a broken block drops; Gathering ones pick it up. */
@Mixin(Block.class)
public class BlockDropsMixin {
	@ModifyExpressionValue(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
	private static List<ItemStack> primordial$toolDrops(List<ItemStack> drops, @Local(argsOnly = true) Entity breaker, @Local(argsOnly = true) ItemStack tool,
			@Local(argsOnly = true) net.minecraft.world.level.Level level, @Local(argsOnly = true) net.minecraft.world.level.block.state.BlockState state,
			@Local(argsOnly = true) net.minecraft.core.BlockPos pos) {
		return ItemEffects.gathering(obujekuto.primordial.item.ToolEffects.finds(ItemEffects.blockDrops(drops, (ServerLevel) level, breaker, tool),
				(ServerLevel) level, pos, state, breaker, tool), (ServerLevel) level, state, breaker, tool);
	}

	@ModifyArg(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"),
			index = 5)
	private static ItemInstance primordial$dropsTool(ItemInstance tool) {
		return tool instanceof ItemStack stack ? VanillaRanks.dropsTool(stack) : tool;
	}
}
