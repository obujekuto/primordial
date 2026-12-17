package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import obujekuto.primordial.rarity.Rarity;

/**
 * Primordial data of an item stack, kept under the "primordial" key of its custom_data component so it
 * survives on vanilla clients and in every inventory. {@code rarity} is the rarity its name and lore were last drawn
 * for, which follows its enchantment count. {@code shard} marks shard, fragment and Diamond Nugget items.
 * {@code pendingShard} is a shard applied in a smithing table whose roll happens once the item reaches an inventory.
 * {@code looted}: the gear came from a mob drop or chest loot, so it takes shards and scraps into fragments.
 */
public record ItemData(Rarity rarity, int itemLevel, boolean broken, Optional<String> shard,
		Optional<String> pendingShard, boolean looted) {
	public static final String KEY = "primordial";
	public static final ItemData DEFAULT = new ItemData(Rarity.COMMON, 0, false, Optional.empty());

	public static final Codec<ItemData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(ItemData::rarity),
			Codec.INT.optionalFieldOf("item_level", 0).forGetter(ItemData::itemLevel),
			Codec.BOOL.optionalFieldOf("broken", false).forGetter(ItemData::broken),
			Codec.STRING.optionalFieldOf("shard").forGetter(ItemData::shard),
			Codec.STRING.optionalFieldOf("pending_shard").forGetter(ItemData::pendingShard),
			Codec.BOOL.optionalFieldOf("looted", false).forGetter(ItemData::looted)
	).apply(instance, ItemData::new));

	public ItemData(Rarity rarity, int itemLevel, boolean broken, Optional<String> shard) {
		this(rarity, itemLevel, broken, shard, Optional.empty(), false);
	}

	public ItemData withRarity(Rarity newRarity) {
		return new ItemData(newRarity, itemLevel, broken, shard, pendingShard, looted);
	}

	public ItemData withItemLevel(int newItemLevel) {
		return new ItemData(rarity, newItemLevel, broken, shard, pendingShard, looted);
	}

	public ItemData withBroken(boolean newBroken) {
		return new ItemData(rarity, itemLevel, newBroken, shard, pendingShard, looted);
	}

	public ItemData withPendingShard(Optional<String> newPendingShard) {
		return new ItemData(rarity, itemLevel, broken, shard, newPendingShard, looted);
	}

	public ItemData withLooted() {
		return new ItemData(rarity, itemLevel, broken, shard, pendingShard, true);
	}

	/** The stack's data, or empty when it has none. */
	public static Optional<ItemData> get(ItemStack stack) {
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		if (customData == null) {
			return Optional.empty();
		}
		return customData.copyTag().read(KEY, CODEC, NbtOps.INSTANCE);
	}

	public static void set(ItemStack stack, ItemData data) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(KEY, CODEC, NbtOps.INSTANCE, data));
	}

	public static void remove(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
	}
}
