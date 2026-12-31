package obujekuto.primordial.mixin.item;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.enchanting.Disenchanting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The grindstone pays XP for the one enchantment it removes. */
@Mixin(targets = "net.minecraft.world.inventory.GrindstoneMenu$4")
public class GrindstoneResultSlotMixin {
	private static final String EXPERIENCE = "Lnet/minecraft/world/inventory/GrindstoneMenu$4;getExperienceFromItem(Lnet/minecraft/world/item/ItemStack;)I";

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$advancement(Player player, ItemStack taken, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer) {
			Advancements.grant(serverPlayer, "treasure/disenchant");
		}
	}

	@ModifyArg(method = "getExperienceAmount", at = @At(value = "INVOKE", target = EXPERIENCE, ordinal = 0))
	private ItemStack primordial$topSlot(ItemStack item, @Local(argsOnly = true) Level level) {
		return Disenchanting.paidFor(item, true, level.registryAccess());
	}

	@ModifyArg(method = "getExperienceAmount", at = @At(value = "INVOKE", target = EXPERIENCE, ordinal = 1))
	private ItemStack primordial$bottomSlot(ItemStack item, @Local(argsOnly = true) Level level) {
		return Disenchanting.paidFor(item, false, level.registryAccess());
	}
}
