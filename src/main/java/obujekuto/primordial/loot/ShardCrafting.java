package obujekuto.primordial.loot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.rarity.Rarity;

/**
 * Using shards: applying one to gear in a smithing table, and combining fragments into a shard in a crafting grid.
 * Shards and fragments never work as their vanilla look-alikes in other recipes.
 */
public final class ShardCrafting {
	private ShardCrafting() {
	}

	/**
	 * The smithing result of a shard on gear of its rarity: the gear marked with the pending shard and a lore line
	 * saying what it will do, but not the roll itself, which happens in {@link #resolve} once the item reaches an
	 * inventory. Empty when the shard doesn't fit the gear or no enchantment can be added.
	 */
	public static ItemStack apply(ItemStack gear, Shard shard, HolderLookup.Provider registries) {
		ItemData data = ItemData.get(gear).orElse(ItemData.DEFAULT);
		int count = ItemModifiers.enchantmentCount(gear);
		boolean adds = shard != Shard.ECHOES;
		if (ItemModifiers.type(gear) == null || data.broken() || data.pendingShard().isPresent() || Rarity.forEnchantments(count) != shard.usedOn()
				|| adds && count >= PrimordialConfig.get().enchanting().maxEnchantments()
				|| !ItemModifiers.addRandom(gear.copy(), registries, top -> 1, ThreadLocalRandom.current())) {
			return ItemStack.EMPTY;
		}
		ItemStack preview = gear.copyWithCount(1);
		List<Component> lore = new ArrayList<>(preview.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
		lore.addFirst(Component.literal(adds ? "+New enchantment" : "Rerolled enchantment").withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false)));
		preview.set(DataComponents.LORE, new ItemLore(lore));
		Rarity after = Rarity.forEnchantments(count + (adds ? 1 : 0));
		preview.set(DataComponents.ITEM_NAME, preview.getPrototype().get(DataComponents.ITEM_NAME).copy().withStyle(after.color()));
		ItemData.set(preview, new ItemData(data.rarity(), data.itemLevel(), false, data.shard(), Optional.of(shard.id())));
		return preview;
	}

	/**
	 * Rolls a pending shard onto the item: Tides and Resonance add an enchantment, Echoes replaces one. The new rank
	 * is the better of two rolls, so shards land higher ranks than books.
	 */
	public static void resolve(ItemStack stack, HolderLookup.Provider registries) {
		ItemData data = ItemData.get(stack).orElseThrow();
		Shard shard = Shard.byId(data.pendingShard().orElseThrow()).orElseThrow();
		ThreadLocalRandom random = ThreadLocalRandom.current();
		if (shard == Shard.ECHOES) {
			List<Holder<Enchantment>> owned = stack.getEnchantments().keySet().stream().filter(e -> !e.is(EnchantmentTags.CURSE)).toList();
			Holder<Enchantment> removed = owned.get(random.nextInt(owned.size()));
			EnchantmentHelper.updateEnchantments(stack, enchantments -> enchantments.removeIf(removed::equals));
		}
		ItemModifiers.addRandom(stack, registries, top -> Math.max(random.nextInt(1, top + 1), random.nextInt(1, top + 1)), random);
		ItemData.set(stack, new ItemData(data.rarity(), data.itemLevel(), data.broken(), data.shard(), Optional.empty()));
		ItemModifiers.draw(stack);
	}

	/**
	 * The crafting result of a grid holding shards, fragments or Diamond Nuggets: a shard when it holds exactly its
	 * fragment count of one shard's fragments, a diamond for nine nuggets, one per slot; otherwise nothing. Null when
	 * the grid holds none, leaving vanilla's.
	 */
	public static ItemStack craft(List<ItemStack> grid) {
		List<ItemStack> filled = grid.stream().filter(stack -> !stack.isEmpty()).toList();
		if (filled.stream().anyMatch(DiamondNuggets::is)) {
			return filled.size() == 9 && filled.stream().allMatch(DiamondNuggets::is) ? new ItemStack(Items.DIAMOND) : ItemStack.EMPTY;
		}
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
