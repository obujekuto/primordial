package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import obujekuto.primordial.loot.ShardCrafting;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.item.BrokenItems;
import obujekuto.primordial.item.GearStats;
import obujekuto.primordial.item.ItemModifiers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public class ItemStackMixin {
	@Unique
	private boolean primordial$seen;

	/** Items at 0 durability stay instead of being destroyed. */
	@WrapOperation(method = "applyDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isBroken()Z"))
	private boolean primordial$neverDestroy(ItemStack stack, Operation<Boolean> original) {
		return false;
	}

	@Inject(method = "setDamageValue", at = @At("TAIL"))
	private void primordial$updateBroken(int damage, CallbackInfo ci) {
		BrokenItems.update((ItemStack) (Object) this);
	}

	/**
	 * A shard applied in a smithing table rolls once the item is in an inventory, so the preview can't show it. Gear
	 * enchanted elsewhere gets its rarity redrawn here too. Level, rarity and attributes are checked when a stack first
	 * shows up in an inventory and then once a second; enchanting and anvils make new stacks.
	 */
	@Inject(method = "inventoryTick", at = @At("HEAD"))
	private void primordial$resolvePendingShard(Level level, Entity entity, EquipmentSlot slot, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (level.isClientSide()) {
			return;
		}
		if (!primordial$seen || (level.getGameTime() + System.identityHashCode(self)) % 20 == 0) {
			primordial$seen = true;
			if (entity instanceof ServerPlayer player) {
				// gear that isn't loot (crafted, traded) comes out below its first holder's level
				GearStats.stamp(self, player.experienceLevel - PrimordialConfig.get().levels().craftedLevelOffset());
			}
			ItemModifiers.refresh(self, entity instanceof ServerPlayer player ? player : null);
			GearStats.apply(self, entity instanceof ServerPlayer player ? player : null);
		}
		Optional<ItemData> before = ItemData.get(self).filter(data -> data.pendingShard().isPresent());
		if (before.isEmpty()) {
			return;
		}
		ShardCrafting.resolve(self, level.registryAccess());
		if (entity instanceof ServerPlayer player) {
			Shard shard = Shard.byId(before.get().pendingShard().get()).orElseThrow();
			Advancements.shardApplied(player, shard, before.get().rarity(), ItemData.get(self).orElseThrow().rarity());
		}
	}
}
