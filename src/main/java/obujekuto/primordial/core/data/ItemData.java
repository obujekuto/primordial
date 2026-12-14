package obujekuto.primordial.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/**
 * Primordial data of an item stack, kept under the "primordial" key of its custom_data component so it
 * survives on vanilla clients and in every inventory. {@code shard} is the shard type for shard items.
 * {@code pendingShard} is a shard applied in a smithing table whose roll happens once the item reaches an inventory.
 */
public record ItemData(Rarity rarity, int itemLevel, List<ModifierRoll> modifiers, boolean broken, Optional<String> shard,
		Optional<String> pendingShard) {
	public static final String KEY = "primordial";
	public static final ItemData DEFAULT = new ItemData(Rarity.COMMON, 0, List.of(), false, Optional.empty());

	public static final Codec<ItemData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(ItemData::rarity),
			Codec.INT.optionalFieldOf("item_level", 0).forGetter(ItemData::itemLevel),
			ModifierRoll.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(ItemData::modifiers),
			Codec.BOOL.optionalFieldOf("broken", false).forGetter(ItemData::broken),
			Codec.STRING.optionalFieldOf("shard").forGetter(ItemData::shard),
			Codec.STRING.optionalFieldOf("pending_shard").forGetter(ItemData::pendingShard)
	).apply(instance, ItemData::new));

	public ItemData(Rarity rarity, int itemLevel, List<ModifierRoll> modifiers, boolean broken, Optional<String> shard) {
		this(rarity, itemLevel, modifiers, broken, shard, Optional.empty());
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
