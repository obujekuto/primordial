package obujekuto.primordial.mixin.quest;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import obujekuto.primordial.quest.SmeltedItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smelt quests: a furnace remembers what it smelted and credits the player who takes the output, like its XP. */
@Mixin(AbstractFurnaceBlockEntity.class)
public class AbstractFurnaceBlockEntityMixin implements SmeltedItems {
	@Unique
	private static final Codec<Map<String, Integer>> primordial$CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT);
	@Unique
	private final Map<String, Integer> primordial$smelted = new HashMap<>();

	@Override
	public Map<String, Integer> primordial$smelted() {
		return primordial$smelted;
	}

	@WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/entity/AbstractFurnaceBlockEntity;burn(Lnet/minecraft/core/NonNullList;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V"))
	private static void primordial$rememberSmelted(NonNullList<ItemStack> items, ItemStack input, ItemStack result, Operation<Void> original,
			@Local(argsOnly = true) AbstractFurnaceBlockEntity furnace) {
		((SmeltedItems) furnace).primordial$smelted().merge(BuiltInRegistries.ITEM.getKey(input.getItem()).toString(), 1, Integer::sum);
		original.call(items, input, result);
	}

	@Inject(method = "saveAdditional", at = @At("TAIL"))
	private void primordial$saveSmelted(ValueOutput output, CallbackInfo ci) {
		if (!primordial$smelted.isEmpty()) {
			output.store("primordial_smelted", primordial$CODEC, primordial$smelted);
		}
	}

	@Inject(method = "loadAdditional", at = @At("TAIL"))
	private void primordial$loadSmelted(ValueInput input, CallbackInfo ci) {
		primordial$smelted.clear();
		input.read("primordial_smelted", primordial$CODEC).ifPresent(primordial$smelted::putAll);
	}

	@Inject(method = "awardUsedRecipesAndPopExperience", at = @At("HEAD"))
	private void primordial$creditSmelted(ServerPlayer player, CallbackInfo ci) {
		primordial$smelted.forEach((id, count) -> Quests.progress(player, QuestTask.Type.SMELT, task -> task.has(id), count));
		primordial$smelted.clear();
	}
}
