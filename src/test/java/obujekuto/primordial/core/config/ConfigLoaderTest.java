package obujekuto.primordial.core.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import obujekuto.primordial.mob.DangerConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigLoaderTest {
	@TempDir
	Path dir;

	@Test
	void emptyFolderGetsStandardValuesAndStarterFiles() throws IOException {
		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(10, config.danger().settleHours());
		assertEquals(0.5, config.player().ironmanHealthMult());
		assertEquals(0.5, config.seasons().springAutumnClearWeather());
		assertTrue(config.systems().temperature());
		assertTrue(config.warnings().isEmpty(), config.warnings().toString());
		assertTrue(config.overrides().isEmpty());
		assertTrue(Files.exists(dir.resolve("primordial.json")));
		assertEquals("{\n  \"$schema\": \"./schema/danger.schema.json\"\n}\n", Files.readString(dir.resolve("danger.json")));
		assertTrue(Files.exists(dir.resolve("schema/danger.schema.json")));
		assertTrue(Files.exists(dir.resolve("schema/primordial.schema.json")));
	}

	@Test
	void serverValuesWinOverTheDefaults() throws IOException {
		write("danger", "{\"settle_hours\": 20, \"settle_curve\": 1}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(20, config.danger().settleHours());
		assertEquals(5, config.danger().spawnSafeRadiusChunks());
		assertEquals(1, config.overrides().size(), "a value equal to the default isn't an override");
		var override = config.overrides().getFirst();
		assertEquals("danger", override.file());
		assertEquals("settle_hours", override.key());
		assertEquals(10, override.defaultValue().getAsDouble());
	}

	@Test
	void badValuesFallBackToTheDefaultWithAWarning() throws IOException {
		write("loot", "{\"fatigue_per_kill\": -1, \"fatigue_radius\": 2.5, \"ore_nuggets\": 1, \"typo_key\": 3}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.1, config.loot().fatiguePerKill());
		assertEquals(32, config.loot().fatigueRadius());
		assertTrue(config.loot().oreNuggets());
		assertEquals(4, config.warnings().size(), config.warnings().toString());
		assertTrue(config.warnings().stream().allMatch(w -> w.startsWith("loot.json: ")));
		assertTrue(config.warnings().stream().anyMatch(w -> w.contains("'typo_key'")));
		assertTrue(config.overrides().isEmpty());
	}

	@Test
	void aMinimumAboveItsMaximumKeepsBothDefaults() throws IOException {
		write("seasons", "{\"rain_min_days\": 3, \"clear_max_days\": 20}");
		write("enchanting", "{\"smith_min_ranks\": 12, \"smith_max_ranks\": 5}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.25, config.seasons().rainMinDays());
		assertEquals(1, config.seasons().rainMaxDays());
		assertEquals(20, config.seasons().clearMaxDays());
		assertEquals(3, config.enchanting().smithMinRanks());
		assertEquals(9, config.enchanting().smithMaxRanks());
		assertEquals(2, config.warnings().size(), config.warnings().toString());
		assertEquals(1, config.overrides().size());
	}

	@Test
	void potionsChangeFieldByField() throws IOException {
		write("potions", "{\"swiftness\": {\"strengths\": [0.5, 0.6, 0.7]}, \"healing\": {\"strengths\": [4]}, \"coffee\": {}}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.7, config.potions().get("swiftness").strength(2));
		assertEquals("minecraft:sugar", config.potions().get("swiftness").ingredient());
		assertEquals(3, config.potions().get("healing").strengths().size());
		assertEquals(2, config.warnings().size(), config.warnings().toString());
	}

	@Test
	void badEntriesKeepTheirBuiltInValues() throws IOException {
		PrimordialConfig defaults = ConfigLoader.read(dir);
		write("food", "{\"minecraft:apple\": {\"saturation\": -1}, \"minecraft:bread\": {\"saturation\": \"lots\"}, \"minecraft:stick\": {\"nutrition\": 1}}");
		write("heat_sources", "{\"minecraft:campfire\": {\"warmth\": \"hot\"}}");
		write("patrol_members", "{\"minecraft:pillager\": {\"from_danger\": 2}}");
		write("damage_targets", "{\"minecraft:zombie\": {\"melee_target\": []}}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(defaults.food(), config.food());
		assertEquals(defaults.heatSources(), config.heatSources());
		assertEquals(defaults.patrolMembers(), config.patrolMembers());
		assertEquals(defaults.damageTargets(), config.damageTargets());
		assertEquals(6, config.warnings().size(), config.warnings().toString());
	}

	@Test
	void brokenFileIsIgnoredAndKept() throws IOException {
		write("player", "{\"ironman_health_mult\": ");
		write("primordial", "{\"systems\": {\"seasons\": false, \"weather\": true, \"loot\": 1}}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.5, config.player().ironmanHealthMult());
		assertFalse(config.systems().seasons());
		assertTrue(config.systems().loot());
		assertEquals(3, config.warnings().size(), config.warnings().toString());
		assertEquals("{\"ironman_health_mult\": ", Files.readString(dir.resolve("player.json")));
	}

	@Test
	void reloadPicksUpChangedFiles() throws IOException {
		assertEquals(8, ConfigLoader.read(dir).enchanting().maxEnchantments());
		write("enchanting", "{\"max_enchantments\": 5}");
		assertEquals(5, ConfigLoader.read(dir).enchanting().maxEnchantments());
	}

	@Test
	void builtInDefaultsAreCompleteAndValid() throws IOException {
		for (var section : ConfigLoader.SECTIONS.entrySet()) {
			Set<String> keys = Arrays.stream(section.getValue().getRecordComponents()).map(ConfigLoader::key)
					.collect(Collectors.toSet());
			JsonObject values = ConfigLoader.builtIn(section.getKey());
			assertEquals(keys, values.keySet(), section.getKey() + " defaults");
			ConfigLoader.build(section.getValue(), values);
			assertEquals(keys, ConfigSchema.descriptions().getAsJsonObject(section.getKey()).keySet(),
					"every value needs a row on the Settings sheet");
		}
	}

	@Test
	void keysAreSnakeCase() {
		assertEquals("ironman_health_mult", key(obujekuto.primordial.player.PlayerConfig.class, "ironmanHealthMult"));
		assertEquals("spawn_safe_radius_chunks", key(DangerConfig.class, "spawnSafeRadiusChunks"));
	}

	private static String key(Class<? extends Record> type, String component) {
		RecordComponent match = Arrays.stream(type.getRecordComponents()).filter(c -> c.getName().equals(component))
				.findFirst().orElseThrow();
		return ConfigLoader.key(match);
	}

	private void write(String file, String json) throws IOException {
		Files.writeString(dir.resolve(file + ".json"), json);
	}
}
