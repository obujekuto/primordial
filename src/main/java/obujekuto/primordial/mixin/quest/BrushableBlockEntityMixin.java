package obujekuto.primordial.mixin.quest;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import obujekuto.primordial.brewing.LuckRolls;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brush quests: a suspicious block brushed until its item comes out. */
@Mixin(BrushableBlockEntity.class)
public class BrushableBlockEntityMixin {
	/** What the brusher's Luck adds; a suspicious block holds one item itself. */
	@Unique
	private List<ItemStack> primordial$extra = List.of();

	@WrapOperation(method = "unpackLootTable", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;J)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
	private ObjectArrayList<ItemStack> primordial$luck(LootTable table, LootParams params, long seed, Operation<ObjectArrayList<ItemStack>> original) {
		if (LuckRolls.twice(params.getLuck(), params.getLevel().getRandom())) {
			primordial$extra = table.getRandomItems(params);
		}
		return original.call(table, params, seed);
	}

	@Inject(method = "dropContent", at = @At("TAIL"))
	private void primordial$dropExtra(ServerLevel level, LivingEntity user, ItemStack brush, CallbackInfo ci) {
		primordial$extra.forEach(stack -> Block.popResource(level, ((BrushableBlockEntity) (Object) this).getBlockPos(), stack));
		primordial$extra = List.of();
	}

	@Inject(method = "brushingCompleted", at = @At("HEAD"))
	private void primordial$quest(ServerLevel level, LivingEntity user, ItemStack brush, CallbackInfo ci) {
		if (user instanceof ServerPlayer player) {
			var state = ((BrushableBlockEntity) (Object) this).getBlockState();
			Quests.progress(player, QuestTask.Type.BRUSH, task -> task.has(state), 1);
		}
	}
}
