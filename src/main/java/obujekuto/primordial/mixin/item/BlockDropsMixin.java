package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.function.Consumer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Unique;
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

/** Smelting tools, and those that find things, change what a broken block drops. */
@Mixin(Block.class)
public class BlockDropsMixin {
	/** Set while a Salvaging tool's drops pop out. */
	@Unique
	private static boolean primordial$salvaged;

	@ModifyExpressionValue(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"))
	private static List<ItemStack> primordial$toolDrops(List<ItemStack> drops, @Local(argsOnly = true) Entity breaker, @Local(argsOnly = true) ItemStack tool,
			@Local(argsOnly = true) net.minecraft.world.level.Level level, @Local(argsOnly = true) net.minecraft.world.level.block.state.BlockState state,
			@Local(argsOnly = true) net.minecraft.core.BlockPos pos) {
		return obujekuto.primordial.item.ToolEffects.finds(ItemEffects.blockDrops(drops, (ServerLevel) level, breaker, tool), (ServerLevel) level, pos, state, breaker, tool);
	}

	/** Salvaging: a chance that nothing but the void or time destroys what the block dropped. */
	@WrapOperation(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
	private static void primordial$salvaging(List<ItemStack> drops, Consumer<ItemStack> pop, Operation<Void> original,
			@Local(argsOnly = true) ItemStack tool, @Local(argsOnly = true) net.minecraft.world.level.Level level) {
		primordial$salvaged = level.getRandom().nextDouble() < ItemEffects.value(tool, "salvaging");
		original.call(drops, pop);
		primordial$salvaged = false;
	}

	@ModifyArg(method = "popResource(Lnet/minecraft/world/level/Level;Ljava/util/function/Supplier;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
	private static Entity primordial$fireproof(Entity item) {
		if (primordial$salvaged) {
			item.setPermanentlyInvulnerable(true);
		}
		return item;
	}

	@ModifyArg(method = "dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"),
			index = 5)
	private static ItemInstance primordial$dropsTool(ItemInstance tool) {
		return tool instanceof ItemStack stack ? VanillaRanks.dropsTool(stack) : tool;
	}
}
