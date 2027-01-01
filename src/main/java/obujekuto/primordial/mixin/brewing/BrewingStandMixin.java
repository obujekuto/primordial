package obujekuto.primordial.mixin.brewing;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.BrewingFuel;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import obujekuto.primordial.brewing.Brewing;
import obujekuto.primordial.brewing.BrewingConfig;
import obujekuto.primordial.brewing.PotionItems;
import obujekuto.primordial.brewing.UnstableBrew;
import obujekuto.primordial.core.config.PrimordialConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The brewing stand runs {@link Brewing}'s recipes: slowly without blaze powder, and roughly when the brew may fail. */
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandMixin {
	@Unique
	private static final int INGREDIENT = 3;
	@Unique
	private static final int FUEL = 4;

	@Shadow
	private NonNullList<ItemStack> items;
	@Shadow
	private int brewTime;
	@Shadow
	private int totalBrewTime;
	@Shadow
	private boolean[] lastPotionCount;
	@Shadow
	private Item ingredient;
	@Shadow
	private int fuel;
	@Shadow
	private int totalFuel;
	/** Of the player who loaded the stand, when the brew began. */
	@Unique
	private double primordial$luck;
	@Unique
	private UnstableBrew primordial$unstable;
	/** The last plan, the bottles and ingredient it was made for, and the config it used. */
	@Unique
	private Brewing.Plan primordial$plan;
	@Unique
	private List<ItemStack> primordial$plannedFor = List.of();
	@Unique
	private PrimordialConfig primordial$plannedWith;

	@Shadow
	protected abstract int getUses(ServerLevel level, BrewingFuel brewingFuel);

	@Shadow
	private boolean[] getPotionBits() {
		throw new AssertionError();
	}

	@Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
	private static void primordial$brew(ServerLevel level, BlockPos pos, BlockState state, BrewingStandBlockEntity stand, CallbackInfo ci) {
		((BrewingStandMixin) (Object) stand).primordial$tick(level, pos, state);
		ci.cancel();
	}

	@Unique
	private void primordial$tick(ServerLevel level, BlockPos pos, BlockState state) {
		BrewingConfig config = PrimordialConfig.get().brewing();
		int fast = config.fueledBrewSeconds() * 20;
		BrewingFuel brewingFuel = items.get(FUEL).get(DataComponents.BREWING_FUEL);
		if (fuel <= 0 && brewingFuel != null) {
			fuel = getUses(level, brewingFuel);
			totalFuel = fuel;
			items.get(FUEL).shrink(1);
			((BlockEntity) (Object) this).setChanged();
		}
		List<ItemStack> bottles = items.subList(0, INGREDIENT);
		if (primordial$unstable != null) {
			if (primordial$unstable.tick(level, pos, bottles)) {
				primordial$unstable = null;
				brewTime = 0;
			} else {
				brewTime = Math.min(primordial$unstable.ticksLeft(), totalBrewTime);
			}
			((BlockEntity) (Object) this).setChanged();
		} else {
			Brewing.Plan plan = primordial$plan();
			if (brewTime > 0) {
				if (plan == null || !items.get(INGREDIENT).is(ingredient)) {
					brewTime = 0;
				} else {
					if (totalBrewTime > fast && fuel > 0) {
						// blaze powder added on the way speeds up the rest
						fuel--;
						brewTime = Math.ceilDiv(brewTime * fast, totalBrewTime);
						totalBrewTime = fast;
					}
					brewTime--;
					double failure = plan.failure(totalBrewTime <= fast, primordial$luck);
					if (failure > 0) {
						UnstableBrew.roughSounds(level, pos);
					}
					if (failure > 0 && brewTime <= UnstableBrew.TICKS) {
						brewTime = Math.max(1, brewTime);
						primordial$unstable = new UnstableBrew(plan, level.getRandom().nextDouble() < failure, bottles);
						primordial$useIngredient(level, pos);
					} else if (brewTime == 0) {
						for (int slot = 0; slot < bottles.size(); slot++) {
							if (!plan.results().get(slot).isEmpty()) {
								bottles.set(slot, plan.results().get(slot));
							}
						}
						primordial$useIngredient(level, pos);
						level.levelEvent(1035, pos, 0);
					}
				}
				((BlockEntity) (Object) this).setChanged();
			} else if (plan != null) {
				totalBrewTime = fuel > 0 ? fast : config.brewSeconds() * 20;
				if (fuel > 0) {
					fuel--;
				}
				brewTime = totalBrewTime;
				ingredient = items.get(INGREDIENT).getItem();
				primordial$luck = level.players().stream().filter(player -> player.containerMenu instanceof BrewingStandMenu menu && menu.getSlot(0).container == (Object) this)
						.findFirst().map(player -> (double) player.getLuck()).orElse(0.0);
				((BlockEntity) (Object) this).setChanged();
			}
		}

		boolean[] bits = getPotionBits();
		// a blast has already broken the stand
		if (!Arrays.equals(bits, lastPotionCount) && level.getBlockState(pos).is(state.getBlock())) {
			lastPotionCount = bits;
			for (int i = 0; i < bits.length; i++) {
				state = state.setValue(BrewingStandBlock.HAS_BOTTLE[i], bits[i]);
			}
			level.setBlock(pos, state, 2);
		}
	}

	/** What the stand would brew, worked out again only when its bottles, ingredient or the config change. */
	@Unique
	private Brewing.Plan primordial$plan() {
		List<ItemStack> inputs = items.subList(0, FUEL);
		boolean same = primordial$plannedWith == PrimordialConfig.get() && primordial$plannedFor.size() == inputs.size();
		for (int slot = 0; same && slot < inputs.size(); slot++) {
			same = ItemStack.isSameItemSameComponents(inputs.get(slot), primordial$plannedFor.get(slot));
		}
		if (!same) {
			primordial$plan = Brewing.plan(items.subList(0, INGREDIENT), items.get(INGREDIENT));
			primordial$plannedFor = inputs.stream().map(ItemStack::copy).toList();
			primordial$plannedWith = PrimordialConfig.get();
		}
		return primordial$plan;
	}

	@Unique
	private void primordial$useIngredient(ServerLevel level, BlockPos pos) {
		// the plan's result stacks go into the slots, so the next brew needs new ones
		primordial$plannedFor = List.of();
		ItemStackTemplate remainder = items.get(INGREDIENT).getItem().getCraftingRemainder();
		items.get(INGREDIENT).shrink(1);
		if (remainder != null) {
			if (items.get(INGREDIENT).isEmpty()) {
				items.set(INGREDIENT, remainder.create());
			} else {
				Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), remainder.create());
			}
		}
	}

	/** Hoppers keep water bottles out of the ingredient slot, which takes potions to mix in. */
	@Inject(method = "canPlaceItem", at = @At("HEAD"), cancellable = true)
	private void primordial$noWaterAsIngredient(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (slot == INGREDIENT && PotionItems.isPotion(stack) && !stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).hasEffects()) {
			cir.setReturnValue(false);
		}
	}
}
