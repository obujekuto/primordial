package obujekuto.primordial.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import obujekuto.primordial.rarity.Rarity;

/**
 * The quest a Quest Book holds, kept under the "primordial_quest" key of its custom_data. A book fresh from a villager
 * holds only its profession; {@code task} is set when the buyer first carries it ({@link Quests#roll}).
 * {@code picked}: the indexes of the task's choices this book asks for (empty = any). {@code seen}: structures a
 * visit quest already counted, by their start chunk.
 */
public record QuestData(String profession, Optional<String> task, Rarity rarity, int count, int progress, int xp, int emeralds,
		List<Integer> picked, List<Long> seen) {
	public static final String KEY = "primordial_quest";

	public static final Codec<QuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("profession").forGetter(QuestData::profession),
			Codec.STRING.optionalFieldOf("task").forGetter(QuestData::task),
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(QuestData::rarity),
			Codec.INT.optionalFieldOf("count", 0).forGetter(QuestData::count),
			Codec.INT.optionalFieldOf("progress", 0).forGetter(QuestData::progress),
			Codec.INT.optionalFieldOf("xp", 0).forGetter(QuestData::xp),
			Codec.INT.optionalFieldOf("emeralds", 0).forGetter(QuestData::emeralds),
			Codec.INT.listOf().optionalFieldOf("picked", List.of()).forGetter(QuestData::picked),
			Codec.LONG.listOf().optionalFieldOf("seen", List.of()).forGetter(QuestData::seen)
	).apply(instance, QuestData::new));

	public boolean done() {
		return task.isPresent() && progress >= count;
	}

	public QuestData withProgress(int newProgress) {
		return new QuestData(profession, task, rarity, count, newProgress, xp, emeralds, picked, seen);
	}

	public QuestData withTask(Optional<String> newTask) {
		return new QuestData(profession, newTask, rarity, count, progress, xp, emeralds, picked, seen);
	}

	public QuestData withSeen(List<Long> newSeen) {
		return new QuestData(profession, task, rarity, count, progress, xp, emeralds, picked, newSeen);
	}

	/** The quest of a Quest Book, or empty for any other stack. */
	public static Optional<QuestData> get(ItemStack stack) {
		if (stack.isEmpty() || !stack.is(Items.KNOWLEDGE_BOOK)) {
			return Optional.empty();
		}
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		return customData == null ? Optional.empty() : customData.copyTag().read(KEY, CODEC, NbtOps.INSTANCE);
	}

	public static void set(ItemStack stack, QuestData data) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(KEY, CODEC, NbtOps.INSTANCE, data));
	}
}
