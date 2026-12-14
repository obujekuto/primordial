package obujekuto.primordial.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.ModifierRolls;
import obujekuto.primordial.rarity.Rarity;

/**
 * Using shards: applying one to gear in a smithing table, and combining fragments into a shard in a crafting grid.
 * Shards and fragments never work as their vanilla look-alikes in other recipes.
 */
public final class ShardCrafting {
	private ShardCrafting() {
	}

	/**
	 * The smithing result of a shard on gear of its rarity: the gear marked with the pending shard, showing
	 * "+New modifier" (or "Rerolled modifier" for Echoes) and its new rarity color, but not the roll itself. The roll
	 * happens in {@link #resolve} once the item reaches an inventory. Empty when the shard doesn't fit the gear.
	 */
	public static ItemStack apply(ItemStack gear, Shard shard) {
		String type = ItemModifiers.type(gear);
		Optional<ItemData> data = ItemData.get(gear);
		if (type == null || data.isEmpty() || data.get().broken() || data.get().pendingShard().isPresent() || data.get().rarity() != shard.usedOn()) {
			return ItemStack.EMPTY;
		}
		List<ModifierRoll> rolls = data.get().modifiers();
		Set<String> taken = rolls.stream().map(ModifierRoll::id).collect(Collectors.toSet());
		boolean room = PrimordialConfig.get().itemModifiers().values().stream()
				.anyMatch(modifier -> modifier.enabled() && modifier.weight() > 0 && modifier.rollsOn().contains(type) && !taken.contains(modifier.id()));
		if (!room || shard == Shard.ECHOES && rolls.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack preview = gear.copyWithCount(1);
		boolean adds = shard != Shard.ECHOES;
		List<Component> lore = new ArrayList<>(preview.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		lore.add(rolls.size(), Component.literal(adds ? "+New modifier" : "Rerolled modifier")
				.withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)));
		preview.set(DataComponents.LORE, new ItemLore(lore));
		Rarity rarity = Rarity.forCount(rolls.size() + (adds ? 1 : 0));
		preview.set(DataComponents.RARITY, net.minecraft.world.item.Rarity.valueOf(rarity.name()));
		ItemData old = data.get();
		ItemData.set(preview, new ItemData(old.rarity(), old.itemLevel(), rolls, false, old.shard(), Optional.of(shard.id())));
		return preview;
	}

	/** Rolls a pending shard onto the item: Tides and Resonance add a modifier, Echoes rerolls one. */
	public static void resolve(ItemStack stack) {
		Optional<ItemData> data = ItemData.get(stack);
		Optional<Shard> shard = data.flatMap(ItemData::pendingShard).flatMap(Shard::byId);
		if (shard.isEmpty()) {
			return;
		}
		var config = PrimordialConfig.get();
		ThreadLocalRandom random = ThreadLocalRandom.current();
		List<ModifierRoll> rolls = new ArrayList<>(data.get().modifiers());
		Set<String> exclude = rolls.stream().map(ModifierRoll::id).collect(Collectors.toSet());
		if (shard.get() == Shard.ECHOES) {
			rolls.remove(random.nextInt(rolls.size()));
		}
		int level = data.get().itemLevel();
		ModifierRolls.rollOne(config.itemModifiers().values(), ItemModifiers.type(stack), exclude, level, config.player().maxLevel(), random)
				.ifPresent(rolls::add);
		ItemModifiers.apply(stack, level, rolls);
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
