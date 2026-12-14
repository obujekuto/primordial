package obujekuto.primordial.rarity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import obujekuto.primordial.core.config.ConfigLoader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModifierRollsTest {
	static Map<String, ModifierDefinition> pool;

	@BeforeAll
	static void load(@TempDir Path dir) throws IOException {
		pool = ConfigLoader.load(dir).itemModifiers();
	}

	@Test
	void everySheetTypeIsKnown() {
		for (ModifierDefinition modifier : pool.values()) {
			assertTrue(ModifierDefinition.ITEM_TYPES.containsAll(modifier.rollsOn()), modifier.id() + " rolls on " + modifier.rollsOn());
		}
	}

	@Test
	void rollsMatchRarityWithoutDuplicatesAndOnlyCompatible() {
		SplittableRandom random = new SplittableRandom(1);
		for (String type : ModifierDefinition.ITEM_TYPES) {
			long compatible = pool.values().stream().filter(m -> m.enabled() && m.rollsOn().contains(type)).count();
			for (Rarity rarity : Rarity.values()) {
				for (int i = 0; i < 200; i++) {
					List<ModifierRoll> rolls = ModifierRolls.roll(pool.values(), type, rarity, 40, 80, random);
					assertEquals(rolls.size(), new HashSet<>(rolls.stream().map(ModifierRoll::id).toList()).size(), "duplicate on " + type);
					rolls.forEach(roll -> assertTrue(pool.get(roll.id()).rollsOn().contains(type), roll.id() + " on " + type));
					if (rarity == Rarity.EPIC && compatible >= 5) {
						assertEquals(5, rolls.size(), "Epic " + type);
					}
					assertTrue(rolls.size() <= compatible);
				}
			}
		}
	}

	@Test
	void itemLevelDecidesWhereValuesLand() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", 0, 0.5, "%", 10, true, List.of("sword"));
		SplittableRandom random = new SplittableRandom(2);
		for (int i = 0; i < 1000; i++) {
			double low = ModifierRolls.rollValue(modifier, 0, 80, random);
			double high = ModifierRolls.rollValue(modifier, 80, 80, random);
			double mid = ModifierRolls.rollValue(modifier, 40, 80, random);
			assertTrue(low <= 0.25, "level 0 rolls the lower half: " + low);
			assertTrue(high >= 0.25, "level 80 rolls the upper half: " + high);
			assertTrue(mid >= 0.12 && mid <= 0.38, "level 40 rolls the middle half: " + mid);
		}
	}

	@Test
	void wholeRangesRollWholeNumbers() {
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 100; i++) {
			double insulation = ModifierRolls.rollValue(pool.get("insulated"), 80, 80, random);
			assertEquals(Math.rint(insulation), insulation);
			assertTrue(insulation >= 4 && insulation <= 7, "level 80 insulation " + insulation);
		}
	}

	@Test
	void loreValues() {
		assertEquals("12% of damage", ModifierRolls.format(0.12, "% of damage"));
		assertEquals("20% chance", ModifierRolls.format(0.2, "chance"));
		assertEquals("3 seconds", ModifierRolls.format(3, "seconds"));
		assertEquals("15% faster", ModifierRolls.format(0.15, "% faster"));
	}

	@Test
	void serverFileChangesAModifier(@TempDir Path dir) throws IOException {
		java.nio.file.Files.writeString(dir.resolve("item_modifiers.json"), """
				{"sharp": {"max": 6, "items": ["sword", "nope"]}, "unknown": {}}""");
		var config = ConfigLoader.load(dir);
		assertEquals(6, config.itemModifiers().get("sharp").max());
		assertEquals(pool.get("sharp").rollsOn(), config.itemModifiers().get("sharp").rollsOn());
		assertEquals(2, config.warnings().size(), config.warnings().toString());
	}
}
