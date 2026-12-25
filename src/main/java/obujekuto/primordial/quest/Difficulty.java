package obujekuto.primordial.quest;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How hard a quest is, from its task's reward. A villager's level decides which ones it sells. */
public enum Difficulty implements StringRepresentable {
	EASY, MEDIUM, HARD;

	public static final Codec<Difficulty> CODEC = StringRepresentable.fromEnum(Difficulty::values);

	public static Difficulty of(QuestTask task) {
		return task.reward() < 3 ? EASY : task.reward() < 5 ? MEDIUM : HARD;
	}

	/** The hardest quests a villager of this level (1 to 5) sells. */
	public static Difficulty ofVillager(int level) {
		return level < 3 ? EASY : level < 5 ? MEDIUM : HARD;
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** "Easy", "Medium" or "Hard". */
	public String title() {
		return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
	}
}
