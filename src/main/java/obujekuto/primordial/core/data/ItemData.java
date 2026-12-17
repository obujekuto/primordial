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
 * for, which follows its enchantment ranks. {@code marker} marks custom items, such as Diamond Nuggets.
 */
public record ItemData(Rarity rarity, boolean broken, Optional<String> marker) {
	public static final String KEY = "primordial";
	public static final ItemData DEFAULT = new ItemData(Rarity.COMMON, false, Optional.empty());

	public static final Codec<ItemData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(ItemData::rarity),
			Codec.BOOL.optionalFieldOf("broken", false).forGetter(ItemData::broken),
			// "shard" is the key the marker was saved under before
			Codec.STRING.optionalFieldOf("shard").forGetter(ItemData::marker)
	).apply(instance, ItemData::new));

	public ItemData withRarity(Rarity newRarity) {
		return new ItemData(newRarity, broken, marker);
	}

	public ItemData withBroken(boolean newBroken) {
		return new ItemData(rarity, newBroken, marker);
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
