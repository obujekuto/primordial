package obujekuto.primordial.quest;

import obujekuto.primordial.core.config.Range;
import obujekuto.primordial.rarity.Rarity;

/** Quest book prices, limits, scaling and rewards. Set in quests.json, from the Settings sheet. */
public record QuestConfig(
		@Range(min = 1, max = 64) int price,
		@Range(min = 1, max = 16) int booksPerRestock,
		@Range(min = 1, max = 9) int maxBooks,
		@Range(min = 0, max = 1) double countPerLevel,
		@Range(min = 1, max = 10) double countMaxScale,
		@Range(min = 0, max = 100) double xpLevels,
		@Range(min = 0, max = 64) int emeraldsBase,
		@Range(min = 0, max = 1000) int weightCommon,
		@Range(min = 0, max = 1000) int weightUncommon,
		@Range(min = 0, max = 1000) int weightRare,
		@Range(min = 0, max = 1000) int weightEpic,
		@Range(min = 0.1, max = 10) double countUncommon,
		@Range(min = 0.1, max = 10) double countRare,
		@Range(min = 0.1, max = 10) double countEpic,
		@Range(min = 0.1, max = 100) double rewardUncommon,
		@Range(min = 0.1, max = 100) double rewardRare,
		@Range(min = 0.1, max = 100) double rewardEpic) {

	public int weight(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> weightCommon;
			case UNCOMMON -> weightUncommon;
			case RARE -> weightRare;
			default -> weightEpic;
		};
	}

	/** How many times the task's count a quest of this rarity asks for. */
	public double count(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> countUncommon;
			case RARE -> countRare;
			default -> countEpic;
		};
	}

	/** How many times the base reward a quest of this rarity pays. */
	public double reward(Rarity rarity) {
		return switch (rarity) {
			case COMMON -> 1;
			case UNCOMMON -> rewardUncommon;
			case RARE -> rewardRare;
			default -> rewardEpic;
		};
	}
}
