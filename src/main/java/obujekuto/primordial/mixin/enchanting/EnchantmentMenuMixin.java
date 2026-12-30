package obujekuto.primordial.mixin.enchanting;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import obujekuto.primordial.enchanting.TableOffers;
import obujekuto.primordial.season.Seasons;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The enchanting table charges the green number itself, {@link TableOffers} decides what it buys, and offers change every morning. */
@Mixin(EnchantmentMenu.class)
public class EnchantmentMenuMixin {
	@Shadow
	@Final
	private RandomSource random;
	@Shadow
	@Final
	private DataSlot enchantmentSeed;
	@Shadow
	@Final
	public int[] costs;
	@Unique
	private Player primordial$player;

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"))
	private void primordial$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
		primordial$player = inventory.player;
	}

	@Inject(method = "getEnchantmentList", at = @At("HEAD"), cancellable = true)
	private void primordial$offers(HolderGetter.Provider access, ItemStack stack, int slot, int price, CallbackInfoReturnable<List<EnchantmentInstance>> cir) {
		// neighboring seeds roll alike, so the row is mixed in
		random.setSeed(Mth.getSeed(enchantmentSeed.get(), slot, 0));
		cir.setReturnValue(TableOffers.roll(random, stack, slot, price, primordial$player.getLuck(),
				access.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE).stream()));
	}

	/** Vanilla takes as many levels as Lapis, which is the row's number. */
	@ModifyArg(method = "lambda$clickMenuButton$0", index = 1, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;onEnchantmentPerformed(Lnet/minecraft/world/item/ItemStack;I)V"))
	private int primordial$chargeThePrice(int lapis) {
		return costs[lapis - 1];
	}

	@WrapOperation(method = {"<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", "lambda$clickMenuButton$0"},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getEnchantmentSeed()I"))
	private int primordial$newOffersEachMorning(Player player, Operation<Integer> original) {
		return (int) Mth.getSeed(original.call(player), (int) Seasons.day(player.level()), 0);
	}
}
