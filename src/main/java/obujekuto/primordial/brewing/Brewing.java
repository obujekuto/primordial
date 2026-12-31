package obujekuto.primordial.brewing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import obujekuto.primordial.core.config.PrimordialConfig;

/** What a brewing stand makes of its bottles and ingredient. Replaces vanilla's brewing recipes. */
public final class Brewing {
	private static final List<Item> UPGRADES = List.of(Items.NETHER_WART, Items.POPPED_CHORUS_FRUIT, Items.SUGAR, Items.REDSTONE, Items.GLOWSTONE_DUST,
			Items.GUNPOWDER, Items.DRAGON_BREATH);

	/**
	 * @param results one per bottle slot; empty where the bottle stays as it is
	 * @param failure chance to fail before fuel and Luck, the riskiest bottle's
	 * @param blast   potions of different types: always the blast
	 */
	public record Plan(List<ItemStack> results, double failure, boolean blast) {
		/** The chance to fail; a safe brew stays safe and a sure failure sure. */
		public double failure(boolean fueled, double luck) {
			BrewingConfig config = PrimordialConfig.get().brewing();
			return failure <= 0 || failure >= 1 ? failure : Math.clamp(failure - (fueled ? config.fuelFailureCut() : 0) - luck * config.luckFailureCut(), 0, 1);
		}
	}

	private record Result(ItemStack stack, double failure) {
		static final Result NONE = new Result(ItemStack.EMPTY, 0);
	}

	private Brewing() {
	}

	/** Items the ingredient slot takes. An unknown id in potions.json is air, which it can't. */
	public static Stream<Item> ingredients() {
		return Stream.of(UPGRADES.stream(), Stream.of(Items.FEATHER), containers(),
				PrimordialConfig.get().potions().values().stream().map(values -> BuiltInRegistries.ITEM.getValue(Identifier.parse(values.ingredient()))))
				.flatMap(items -> items).filter(item -> item != Items.AIR).distinct();
	}

	public static Stream<Item> containers() {
		return Stream.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);
	}

	/** The brew these would start, or null when nothing changes. */
	public static Plan plan(List<ItemStack> bottles, ItemStack ingredient) {
		if (ingredient.isEmpty()) {
			return null;
		}
		boolean mixing = PotionItems.isPotion(ingredient);
		if (mixing && !PotionItems.contents(ingredient).hasEffects()) {
			return null;
		}
		if (mixing && bottles.stream().anyMatch(bottle -> PotionItems.isPotion(bottle) && PotionItems.contents(bottle).hasEffects() && !bottle.is(ingredient.getItem()))) {
			return new Plan(Collections.nCopies(bottles.size(), ItemStack.EMPTY), 1, true);
		}
		List<Result> results = bottles.stream().map(bottle -> !PotionItems.isPotion(bottle) ? Result.NONE
				: mixing ? mix(bottle, ingredient) : brew(bottle, ingredient.getItem())).toList();
		if (results.stream().allMatch(result -> result.stack().isEmpty())) {
			return null;
		}
		double failure = results.stream().mapToDouble(Result::failure).max().orElse(0);
		return new Plan(results.stream().map(Result::stack).toList(), failure, false);
	}

	/** The ingredient's effects join the bottle's; potions that share one don't mix, nor do instant ones. */
	private static Result mix(ItemStack bottle, ItemStack ingredient) {
		List<Dose> doses = new ArrayList<>(PotionItems.doses(bottle));
		List<Dose> added = PotionItems.doses(ingredient);
		if (doses.isEmpty() || added.isEmpty() || Stream.concat(doses.stream(), added.stream()).anyMatch(dose -> dose.kind().instant())
				|| doses.stream().anyMatch(dose -> added.stream().anyMatch(other -> !Collections.disjoint(dose.kind().effects, other.kind().effects)))) {
			return Result.NONE;
		}
		doses.addAll(added);
		BrewingConfig config = PrimordialConfig.get().brewing();
		double failure = doses.size() == 2 ? config.mixTwoFailure() : doses.size() == 3 ? config.mixThreeFailure() : 1;
		return new Result(PotionItems.of(bottle.getItem(), doses), failure);
	}

	private static Result brew(ItemStack bottle, Item ingredient) {
		if (ingredient == Items.GUNPOWDER) {
			return bottle.is(Items.POTION) ? new Result(convert(bottle, Items.SPLASH_POTION), 0) : Result.NONE;
		}
		if (ingredient == Items.DRAGON_BREATH) {
			return bottle.is(Items.SPLASH_POTION) && !PotionItems.isSilence(bottle) ? new Result(convert(bottle, Items.LINGERING_POTION), 0) : Result.NONE;
		}
		PotionContents contents = PotionItems.contents(bottle);
		List<Dose> doses = PotionItems.doses(bottle);
		if (!contents.is(Potions.WATER) && doses.size() != 1) {
			return Result.NONE;
		}
		if (ingredient == Items.FEATHER) {
			return contents.is(Potions.WATER) && !bottle.is(Items.LINGERING_POTION) ? new Result(PotionItems.silence(bottle.getItem()), 0) : Result.NONE;
		}
		String from = contents.is(Potions.WATER) ? "water" : doses.getFirst().kind().id;
		String id = BuiltInRegistries.ITEM.getKey(ingredient).toString();
		for (PotionKind kind : PotionKind.values()) {
			if (kind.config().ingredient().equals(id) && kind.config().from().contains(from)) {
				Dose dose = doses.isEmpty() ? new Dose(kind, 1, 0)
						: new Dose(kind, kind.ranked ? doses.getFirst().rank() : 1, kind.instant() ? 0 : doses.getFirst().step());
				return new Result(PotionItems.of(bottle.getItem(), List.of(dose)), 0);
			}
		}
		return doses.isEmpty() ? Result.NONE : upgrade(bottle.getItem(), doses.getFirst(), ingredient);
	}

	/** Nether wart and popped chorus fruit raise the rank; sugar, redstone and glowstone dust the duration. Skipping steps can fail. */
	private static Result upgrade(Item container, Dose dose, Item ingredient) {
		int rank = ingredient == Items.NETHER_WART ? 2 : ingredient == Items.POPPED_CHORUS_FRUIT ? 3 : 0;
		int step = ingredient == Items.SUGAR ? 1 : ingredient == Items.REDSTONE ? 2 : ingredient == Items.GLOWSTONE_DUST ? 3 : 0;
		boolean ranksUp = dose.kind().ranked && rank > dose.rank();
		if (!ranksUp && (dose.kind().instant() || step <= dose.step())) {
			return Result.NONE;
		}
		int skipped = (ranksUp ? rank - dose.rank() : step - dose.step()) - 1;
		BrewingConfig config = PrimordialConfig.get().brewing();
		double failure = skipped == 0 ? 0 : skipped == 1 ? config.skipOneFailure() : config.skipTwoFailure();
		return new Result(PotionItems.of(container, List.of(ranksUp ? new Dose(dose.kind(), rank, dose.step()) : new Dose(dose.kind(), dose.rank(), step))), failure);
	}

	private static ItemStack convert(ItemStack bottle, Item container) {
		List<Dose> doses = PotionItems.doses(bottle);
		return !doses.isEmpty() ? PotionItems.of(container, doses)
				: PotionItems.isSilence(bottle) ? PotionItems.silence(container)
				: PotionItems.isStrange(bottle) ? PotionItems.strange(container, PotionItems.contents(bottle).customEffects()) : bottle.transmuteCopy(container, 1);
	}
}
