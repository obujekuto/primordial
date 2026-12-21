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
	static Map<String, ModifierDefinition> mobPool;

	@BeforeAll
	static void load(@TempDir Path dir) throws IOException {
		var config = ConfigLoader.load(dir);
		pool = config.itemModifiers();
		mobPool = config.mobModifiers();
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
					List<ModifierRoll> rolls = ModifierRolls.roll(pool.values(), type, rarity, 0.5, random);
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
	void ranksRiseEvenlyFromMinToMax() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", "", 0.1, 0.4, "%", 10, true, List.of("sword"), 0);
		assertEquals(0.1, modifier.value(1, 10), 1e-9);
		assertEquals(0.2, modifier.value(4, 10), 1e-9);
		assertEquals(0.4, modifier.value(10, 10), 1e-9);
		ModifierDefinition whole = new ModifierDefinition("y", "Y", "", 1, 7, "", 10, true, List.of("helmet"), 0);
		assertEquals(4, whole.value(5, 10));
		ModifierDefinition single = new ModifierDefinition("z", "Z", "", 1, 1, "", 10, true, List.of("helmet"), 0);
		assertEquals(1, single.ranks(10));
	}

	@Test
	void dangerDecidesTheRank() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", "", 0.1, 1, "%", 10, true, List.of("zombie"), 0);
		SplittableRandom random = new SplittableRandom(2);
		for (int i = 0; i < 1000; i++) {
			int low = ModifierRolls.rollRank(modifier, 0, random);
			int high = ModifierRolls.rollRank(modifier, 1, random);
			int mid = ModifierRolls.rollRank(modifier, 0.5, random);
			assertTrue(low >= 1 && low <= 2, "danger 0 rolls I or II: " + low);
			assertTrue(high >= 9, "danger 1 rolls IX or X: " + high);
			assertTrue(mid >= 5 && mid <= 7, "danger 0.5 rolls about VI: " + mid);
		}
	}

	@Test
	void fromDangerSetsTheLowestRank() {
		ModifierDefinition late = new ModifierDefinition("late", "Late", "", 0.1, 1, "%", 10, true, List.of("zombie"), 0.5);
		SplittableRandom random = new SplittableRandom(4);
		for (int i = 0; i < 100; i++) {
			assertTrue(ModifierRolls.rollRank(late, 0.5, random) >= 6, "danger 0.5 starts at VI");
		}
	}

	@Test
	void rankedValuesFollowTheRank() {
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 100; i++) {
			ModifierRoll armored = ModifierRolls.ranked(mobPool.get("armored"), 1, random);
			assertEquals(mobPool.get("armored").value(armored.rank(), ModifierRolls.RANKS), armored.value());
			assertEquals(Math.rint(armored.value()), armored.value(), "whole range, whole values");
		}
		ModifierDefinition blinking = mobPool.get("blinking");
		assertEquals(15, blinking.value(1, ModifierRolls.RANKS), "Blinking I waits longest");
		assertEquals(6, blinking.value(10, ModifierRolls.RANKS), "Blinking X waits least");
		assertEquals("X", ModifierRolls.roman(10));
		assertEquals("IV", ModifierRolls.roman(4));
	}

	@Test
	void loreValues() {
		assertEquals("12% Lifesteal", ModifierRolls.format(0.12, "{}% Lifesteal"));
		assertEquals("3s Burn on Hit", ModifierRolls.format(3, "{}s Burn on Hit"));
		assertEquals("+1.5 Armor Toughness", ModifierRolls.format(1.5, "+{} Armor Toughness"));
	}

	@Test
	void serverFileChangesAModifier(@TempDir Path dir) throws IOException {
		java.nio.file.Files.writeString(dir.resolve("item_modifiers.json"), """
				{"long_reach": {"max": 6, "items": ["sword", "nope"]}, "unknown": {}}""");
		var config = ConfigLoader.load(dir);
		assertEquals(6, config.itemModifiers().get("long_reach").max());
		assertEquals(pool.get("long_reach").rollsOn(), config.itemModifiers().get("long_reach").rollsOn());
		assertEquals(2, config.warnings().size(), config.warnings().toString());
	}

	@Test
	void modifiersWaitForTheirDanger() {
		ModifierDefinition late = new ModifierDefinition("late", "Late", "", 1, 2, "", 10, true, List.of("zombie"), 0.5);
		assertTrue(ModifierRolls.roll(List.of(late), "zombie", 1, 0.49, new SplittableRandom(1)).isEmpty(), "not below danger 0.5");
		assertEquals(1, ModifierRolls.roll(List.of(late), "zombie", 1, 0.5, new SplittableRandom(1)).size());
	}
}
