package obujekuto.primordial.quest;

import java.util.Map;

/** Items a furnace smelted since a player last took its output, by item id; added to furnaces by a mixin. */
public interface SmeltedItems {
	Map<String, Integer> primordial$smelted();
}
