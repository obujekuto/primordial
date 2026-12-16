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
	void ranksRiseEvenlyFromMinToMax() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", "", 0.1, 0.4, "%", 10, true, List.of("sword"), 1);
		assertEquals(0.1, modifier.value(1, 10), 1e-9);
		assertEquals(0.2, modifier.value(4, 10), 1e-9);
		assertEquals(0.4, modifier.value(10, 10), 1e-9);
		ModifierDefinition whole = new ModifierDefinition("y", "Y", "", 1, 7, "", 10, true, List.of("helmet"), 1);
		assertEquals(4, whole.value(5, 10));
		ModifierDefinition single = new ModifierDefinition("z", "Z", "", 1, 1, "", 10, true, List.of("helmet"), 1);
		assertEquals(1, single.ranks(10));
	}

	@Test
	void itemRarityFollowsEnchantmentCount() {
		assertEquals(Rarity.COMMON, Rarity.forEnchantments(0));
		assertEquals(Rarity.UNCOMMON, Rarity.forEnchantments(1));
		assertEquals(Rarity.RARE, Rarity.forEnchantments(6));
		assertEquals(Rarity.EPIC, Rarity.forEnchantments(10));
		SplittableRandom random = new SplittableRandom(4);
		for (int i = 0; i < 200; i++) {
			int epic = Rarity.EPIC.enchantmentCount(10, random);
			assertTrue(epic >= 7 && epic <= 10, "Epic " + epic);
			int rare = Rarity.RARE.enchantmentCount(10, random);
			assertTrue(rare >= 4 && rare <= 6, "Rare " + rare);
		}
	}

	@Test
	void itemLevelDecidesWhereValuesLand() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", "", 0, 0.5, "%", 10, true, List.of("sword"), 1);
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
	void modifiersWaitForTheirLevel() {
		ModifierDefinition late = new ModifierDefinition("late", "Late", "", 1, 2, "", 10, true, List.of("zombie"), 40);
		assertTrue(ModifierRolls.roll(List.of(late), "zombie", 1, 39, 80, new SplittableRandom(1)).isEmpty(), "not below level 40");
		assertEquals(1, ModifierRolls.roll(List.of(late), "zombie", 1, 40, 80, new SplittableRandom(1)).size());
	}
}
