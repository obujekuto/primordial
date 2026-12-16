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
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import obujekuto.primordial.enchanting.EnchantingConfig;
import obujekuto.primordial.level.LevelsConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigLoaderTest {
	@TempDir
	Path dir;

	@Test
	void emptyFolderGetsStandardValuesAndStarterFiles() throws IOException {
		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.034, config.levels().mobHealthPerLevel());
		assertEquals(20, config.player().playerHealthMin());
		assertTrue(config.systems().temperature());
		assertTrue(config.warnings().isEmpty(), config.warnings().toString());
		assertTrue(config.overrides().isEmpty());
		assertTrue(Files.exists(dir.resolve("primordial.json")));
		assertEquals("{\n  \"$schema\": \"./schema/levels.schema.json\"\n}\n", Files.readString(dir.resolve("levels.json")));
		assertTrue(Files.exists(dir.resolve("schema/levels.schema.json")));
		assertTrue(Files.exists(dir.resolve("schema/primordial.schema.json")));
	}

	@Test
	void oldPresetIsIgnoredWithAWarning() throws IOException {
		write("primordial", "{\"preset\": \"hardcore\"}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.034, config.levels().mobHealthPerLevel());
		assertEquals(1, config.warnings().size(), config.warnings().toString());
	}

	@Test
	void serverValuesWinOverTheDefaults() throws IOException {
		write("levels", "{\"mob_health_per_level\": 0.2, \"overworld_distance\": 20000}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.2, config.levels().mobHealthPerLevel());
		assertEquals(0.014, config.levels().mobDamagePerLevel());
		assertEquals(1, config.overrides().size(), "a value equal to the default isn't an override");
		var override = config.overrides().getFirst();
		assertEquals("levels", override.file());
		assertEquals("mob_health_per_level", override.key());
		assertEquals(0.034, override.defaultValue().getAsDouble());
	}

	@Test
	void badValuesFallBackToTheDefaultWithAWarning() throws IOException {
		write("levels", "{\"mob_health_per_level\": -1, \"zone_min_width\": 2.5, \"gray_mob_drops\": 1, \"typo_key\": 3}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.034, config.levels().mobHealthPerLevel());
		assertEquals(6, config.levels().zoneMinWidth());
		assertFalse(config.levels().grayMobDrops());
		assertEquals(4, config.warnings().size(), config.warnings().toString());
		assertTrue(config.warnings().stream().allMatch(w -> w.startsWith("levels.json: ")));
		assertTrue(config.warnings().stream().anyMatch(w -> w.contains("'typo_key'")));
		assertTrue(config.overrides().isEmpty());
	}

	@Test
	void enumValuesUseLowercaseNames() throws IOException {
		write("hud", "{\"banner_mode\": \"actionbar\"}");
		assertEquals(obujekuto.primordial.hud.HudConfig.BannerMode.ACTIONBAR, ConfigLoader.read(dir).hud().bannerMode());

		write("hud", "{\"banner_mode\": \"chat\"}");
		PrimordialConfig config = ConfigLoader.read(dir);
		assertEquals(obujekuto.primordial.hud.HudConfig.BannerMode.TITLE, config.hud().bannerMode());
		assertEquals(List.of("hud.json: 'banner_mode' must be one of title, actionbar, off; using \"title\""), config.warnings());
	}

	@Test
	void brokenFileIsIgnoredAndKept() throws IOException {
		write("player", "{\"player_health_min\": ");
		write("primordial", "{\"systems\": {\"seasons\": false, \"weather\": true, \"loot\": 1}}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(20, config.player().playerHealthMin());
		assertFalse(config.systems().seasons());
		assertTrue(config.systems().loot());
		assertEquals(3, config.warnings().size(), config.warnings().toString());
		assertEquals("{\"player_health_min\": ", Files.readString(dir.resolve("player.json")));
	}

	@Test
	void reloadPicksUpChangedFiles() throws IOException {
		assertEquals(20, ConfigLoader.read(dir).enchanting().lapis1());
		write("enchanting", "{\"lapis_1\": 5}");
		assertEquals(5, ConfigLoader.read(dir).enchanting().lapis1());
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
		assertEquals("player_health_min", key(obujekuto.primordial.player.PlayerConfig.class, "playerHealthMin"));
		assertEquals("lapis_1", key(EnchantingConfig.class, "lapis1"));
		assertEquals("gray_per_10", key(LevelsConfig.class, "grayPer10"));
		assertEquals("depth_level_spread", key(LevelsConfig.class, "depthLevelSpread"));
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
