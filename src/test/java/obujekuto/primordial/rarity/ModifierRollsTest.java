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
	static Map<String, MobModifier> mobPool;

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
	void rollsAreDifferentAndOnlyOnAllowedMobs() {
		SplittableRandom random = new SplittableRandom(1);
		for (String mob : List.of("zombie", "skeleton", "creeper", "warden")) {
			long allowed = mobPool.values().stream().filter(m -> m.enabled() && m.mobs().contains(mob)).count();
			for (int count = 0; count <= 6; count++) {
				for (int i = 0; i < 200; i++) {
					List<String> rolls = ModifierRolls.roll(mobPool.values(), mob, count, 1, random);
					assertEquals(Math.min(count, allowed), new HashSet<>(rolls).size(), "different ones on " + mob);
					rolls.forEach(id -> assertTrue(mobPool.get(id).mobs().contains(mob), id + " on " + mob));
				}
			}
		}
	}

	@Test
	void ranksRiseEvenlyFromMinToMax() {
		ModifierDefinition modifier = new ModifierDefinition("x", "X", "", 0.1, 0.4, "%", 10, true, List.of("sword"));
		assertEquals(0.1, modifier.value(1, 10), 1e-9);
		assertEquals(0.2, modifier.value(4, 10), 1e-9);
		assertEquals(0.4, modifier.value(10, 10), 1e-9);
		ModifierDefinition whole = new ModifierDefinition("y", "Y", "", 1, 7, "", 10, true, List.of("helmet"));
		assertEquals(4, whole.value(5, 10));
		ModifierDefinition single = new ModifierDefinition("z", "Z", "", 1, 1, "", 10, true, List.of("helmet"));
		assertEquals(1, single.ranks(10));
	}

	@Test
	void loreValues() {
		assertEquals("12% Lifesteal", ModifierRolls.format(0.12, "{}% Lifesteal"));
		assertEquals("0.2% per Block", ModifierRolls.format(0.002, "{}% per Block"));
		assertEquals("Light 3.6", ModifierRolls.format(3.6000000000000005, "Light {}"));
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
	void serverFileChangesAMobModifier(@TempDir Path dir) throws IOException {
		java.nio.file.Files.writeString(dir.resolve("mob_modifiers.json"), """
				{"armored": {"value": 4, "max": 6}}""");
		var config = ConfigLoader.load(dir);
		assertEquals(4, config.mobModifiers().get("armored").value());
		assertEquals(1, config.warnings().size(), "mob modifiers have no max: " + config.warnings());
	}

	@Test
	void modifiersWaitForTheirDanger() {
		MobModifier late = new MobModifier("late", "Late", "", 1, "", 10, true, List.of("zombie"), 0.5);
		assertTrue(ModifierRolls.roll(List.of(late), "zombie", 1, 0.49, new SplittableRandom(1)).isEmpty(), "not below danger 0.5");
		assertEquals(1, ModifierRolls.roll(List.of(late), "zombie", 1, 0.5, new SplittableRandom(1)).size());
	}
}
