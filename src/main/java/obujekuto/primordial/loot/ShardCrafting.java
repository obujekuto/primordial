package obujekuto.primordial.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.world.item.ItemStack;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.ModifierRolls;

/**
 * Using shards: applying one to gear in a smithing table, and combining fragments into a shard in a crafting grid.
 * Shards and fragments never work as their vanilla look-alikes in other recipes.
 */
public final class ShardCrafting {
	private ShardCrafting() {
	}

	/**
	 * The smithing result of a shard on gear of its rarity: Tides and Resonance add a modifier (which can raise the
	 * rarity), Echoes rerolls one. The roll is seeded by the gear itself, so taking the item out and back in shows
	 * the same result. Empty when the shard doesn't fit the gear.
	 */
	public static ItemStack apply(ItemStack gear, Shard shard) {
		String type = ItemModifiers.type(gear);
		Optional<ItemData> data = ItemData.get(gear);
		if (type == null || data.isEmpty() || data.get().broken() || data.get().rarity() != shard.usedOn()) {
			return ItemStack.EMPTY;
		}
		var config = PrimordialConfig.get();
		Random random = new Random(ItemStack.hashItemAndComponents(gear) * 31L + shard.ordinal());
		List<ModifierRoll> rolls = new ArrayList<>(data.get().modifiers());
		Set<String> exclude = rolls.stream().map(ModifierRoll::id).collect(Collectors.toSet());
		if (shard == Shard.ECHOES) {
			rolls.remove(random.nextInt(rolls.size()));
		}
		int level = data.get().itemLevel();
		Optional<ModifierRoll> added = ModifierRolls.rollOne(config.itemModifiers().values(), type, exclude, level, config.player().maxLevel(), random);
		if (added.isEmpty()) {
			return ItemStack.EMPTY;
		}
		rolls.add(added.get());
		ItemStack result = gear.copyWithCount(1);
		ItemModifiers.apply(result, level, rolls);
		return result;
	}

	/**
	 * The crafting result of a grid holding shards or fragments: a shard when it holds exactly its fragment count
	 * of one shard's fragments, one per slot; otherwise nothing. Null when the grid holds none, leaving vanilla's.
	 */
	public static ItemStack craft(List<ItemStack> grid) {
		List<ItemStack> filled = grid.stream().filter(stack -> !stack.isEmpty()).toList();
		boolean ours = filled.stream().anyMatch(stack -> ShardItems.ofShard(stack).isPresent() || ShardItems.ofFragment(stack).isPresent());
		if (!ours) {
			return null;
		}
		Optional<Shard> shard = ShardItems.ofFragment(filled.getFirst());
		boolean fragments = shard.isPresent() && filled.stream().allMatch(stack -> ShardItems.ofFragment(stack).equals(shard));
		if (!fragments || filled.size() != PrimordialConfig.get().loot().shard(shard.get()).fragmentsPerShard()) {
			return ItemStack.EMPTY;
		}
		return ShardItems.shard(shard.get(), 1);
	}
}
