package obujekuto.primordial.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import obujekuto.primordial.rarity.Rarity;

/**
 * The quest a Quest Book holds, kept under the "primordial_quest" key of its custom_data. A book fresh from a villager
 * holds only its profession and difficulty; {@code task} is set when the buyer first carries it ({@link Quests#roll}).
 * {@code counts} and {@code progress}: one number per objective ({@link Quests#goals}).
 * {@code picked}: the indexes of the task's choices this book asks for (empty = any). {@code seen}: structures a
 * visit quest already counted, by their start chunk.
 */
public record QuestData(String profession, Difficulty difficulty, Optional<String> task, Rarity rarity, List<Integer> counts, List<Integer> progress, int xp, int emeralds,
		List<Integer> picked, List<Long> seen) {
	public static final String KEY = "primordial_quest";

	public static final Codec<QuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("profession").forGetter(QuestData::profession),
			Difficulty.CODEC.optionalFieldOf("difficulty", Difficulty.EASY).forGetter(QuestData::difficulty),
			Codec.STRING.optionalFieldOf("task").forGetter(QuestData::task),
			Rarity.CODEC.optionalFieldOf("rarity", Rarity.COMMON).forGetter(QuestData::rarity),
			ExtraCodecs.compactListCodec(Codec.INT).optionalFieldOf("count", List.of()).forGetter(QuestData::counts),
			ExtraCodecs.compactListCodec(Codec.INT).optionalFieldOf("progress", List.of()).forGetter(QuestData::progress),
			Codec.INT.optionalFieldOf("xp", 0).forGetter(QuestData::xp),
			Codec.INT.optionalFieldOf("emeralds", 0).forGetter(QuestData::emeralds),
			Codec.INT.listOf().optionalFieldOf("picked", List.of()).forGetter(QuestData::picked),
			Codec.LONG.listOf().optionalFieldOf("seen", List.of()).forGetter(QuestData::seen)
	).apply(instance, QuestData::new));

	public boolean done() {
		return task.isPresent() && IntStream.range(0, counts.size()).allMatch(this::done);
	}

	public boolean done(int goal) {
		return progress(goal) >= counts.get(goal);
	}

	/** Progress of one objective; a book with none yet stores no numbers. */
	public int progress(int goal) {
		return goal < progress.size() ? progress.get(goal) : 0;
	}

	public QuestData withProgress(int goal, int value) {
		List<Integer> updated = IntStream.range(0, counts.size()).mapToObj(i -> i == goal ? value : progress(i)).toList();
		return new QuestData(profession, difficulty, task, rarity, counts, updated, xp, emeralds, picked, seen);
	}

	public QuestData withTask(Optional<String> newTask) {
		return new QuestData(profession, difficulty, newTask, rarity, counts, progress, xp, emeralds, picked, seen);
	}

	public QuestData withSeen(List<Long> newSeen) {
		return new QuestData(profession, difficulty, task, rarity, counts, progress, xp, emeralds, picked, newSeen);
	}

	/** The quest of a Quest Book, or empty for any other stack. */
	public static Optional<QuestData> get(ItemStack stack) {
		if (stack.isEmpty() || !stack.is(Items.WRITTEN_BOOK)) {
			return Optional.empty();
		}
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		return customData == null ? Optional.empty() : customData.copyTag().read(KEY, CODEC, NbtOps.INSTANCE);
	}

	public static void set(ItemStack stack, QuestData data) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.store(KEY, CODEC, NbtOps.INSTANCE, data));
	}
}
