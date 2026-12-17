package obujekuto.primordial.mixin.loot;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import obujekuto.primordial.advancement.Advancements;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.loot.Scrapping;
import obujekuto.primordial.loot.ShardItems;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.Level;

/** Taking scrap fragments may also give a whole shard, before the grindstone clears its inputs. */
@Mixin(targets = "net.minecraft.world.inventory.GrindstoneMenu$4")
public class GrindstoneResultSlotMixin {
	@Shadow
	@Final
	GrindstoneMenu this$0;

	/** A scrap gives fragments, not the XP vanilla gives for grinding enchantments off. */
	@Inject(method = "getExperienceAmount", at = @At("HEAD"), cancellable = true)
	private void primordial$noScrapXp(Level level, CallbackInfoReturnable<Integer> cir) {
		Container inputs = ((GrindstoneMenuAccessor) this$0).primordial$repairSlots();
		if (Scrapping.of(inputs.getItem(0), inputs.getItem(1)).or(() -> Scrapping.of(inputs.getItem(1), inputs.getItem(0))).isPresent()) {
			cir.setReturnValue(0);
		}
	}

	@Inject(method = "onTake", at = @At("HEAD"))
	private void primordial$wholeShard(Player player, ItemStack taken, CallbackInfo ci) {
		Container inputs = ((GrindstoneMenuAccessor) this$0).primordial$repairSlots();
		Advancements.repaired(player, java.util.List.of(inputs.getItem(0), inputs.getItem(1)), taken);
		Scrapping.of(inputs.getItem(0), inputs.getItem(1)).or(() -> Scrapping.of(inputs.getItem(1), inputs.getItem(0))).ifPresent(scrap -> {
			ServerPlayer serverPlayer = player instanceof ServerPlayer p ? p : null;
			if (serverPlayer != null) {
				Advancements.grant(serverPlayer, "treasure/scrap");
			}
			if (ThreadLocalRandom.current().nextDouble() < scrap.wholeChance()) {
				if (serverPlayer != null) {
					Advancements.grant(serverPlayer, "treasure/lucky_scrap");
				}
				ItemStack shard = ShardItems.shard(scrap.shard(), 1);
				if (!player.getInventory().add(shard) && player.level() instanceof ServerLevel level) {
					player.spawnAtLocation(level, shard);
				}
			}
		});
	}
}
