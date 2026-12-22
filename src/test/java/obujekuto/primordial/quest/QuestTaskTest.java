package obujekuto.primordial.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestTaskTest {
	private static final QuestTask SHEAR = new QuestTask("shepherd", QuestTask.Type.SHEAR,
			List.of(List.of("white"), List.of("gray", "light_gray"), List.of("blue")), 1, "", 0, List.of(8), true, 1, "Shear {target} sheep", "");

	@Test
	void narrowKeepsOnlyThePickedChoices() {
		QuestTask picked = SHEAR.narrow(List.of(1));
		assertEquals(List.of("gray", "light_gray"), picked.targets(), "a + choice stays together");
		assertTrue(picked.has("light_gray"));
		assertFalse(picked.has("white"));
		assertEquals(SHEAR, SHEAR.narrow(List.of()), "no picks keeps every choice");
	}

	@Test
	void wildcardTakesAnything() {
		QuestTask any = new QuestTask("any", QuestTask.Type.KILL, List.of(List.of("*")), 0, "", 0, List.of(1), false, 1, "Kill {target}", "");
		assertTrue(any.has("minecraft:zombie"));
	}

	@Test
	void everyDefaultTaskCanPick(@TempDir Path dir) throws IOException {
		var pool = ConfigLoader.load(dir).questPool();
		assertFalse(pool.isEmpty());
		pool.forEach((id, task) -> {
			assertTrue(task.picks() <= task.choices().size(), id + " picks more than it has");
			assertFalse(task.choices().isEmpty(), id + " has no targets");
			assertFalse(task.story().isBlank(), id + " has no book text");
			assertTrue(task.story().length() <= 170, id + "'s book text doesn't fit a page");
		});
	}

	@Test
	void targetNamesFitTheText() {
		assertEquals("Shoot down skeletons", QuestText.fill("Shoot down {target}", "Skeleton", true));
		assertEquals("Cook raw beef", QuestText.fill("Cook raw {target}", "Raw Beef", true));
		assertEquals("Cook raw cod", QuestText.fill("Cook raw {target}", "Raw Cod", true));
		assertEquals("Find an ancient city", QuestText.fill("Find a {target}", "Ancient City", false));
		assertEquals("Slay the wither", QuestText.fill("Slay the {target}", "Wither", true));
		assertEquals("Tame wolves", QuestText.fill("Tame {target}", "Wolf", true));
		assertEquals("Shear blue sheep", QuestText.fill("Shear {target}", "Blue Sheep", true));
		assertEquals("Kill vindicators", QuestText.fill("Kill {target}", "Vindicator", true));
		assertEquals("Catch pufferfish", QuestText.fill("Catch {target}", "Pufferfish", true));
		assertEquals("Defeat iron golems", QuestText.fill("Defeat {target}", "Iron Golem", true));
		assertEquals("Kill endermen", QuestText.fill("Kill {target}", "Enderman", true));
		assertEquals("Place bookshelves", QuestText.fill("Place {target}", "Bookshelf", true));
		assertEquals("Harvest berries", QuestText.fill("Harvest {target}", "Berry", true));
	}
}
