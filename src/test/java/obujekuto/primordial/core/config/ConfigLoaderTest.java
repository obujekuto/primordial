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
import obujekuto.primordial.core.config.PrimordialConfig.Preset;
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

		assertEquals(Preset.STANDARD, config.preset());
		assertEquals(0.04, config.levels().mobHealthPerLevel());
		assertEquals(10, config.player().playerHealthMin());
		assertTrue(config.systems().temperature());
		assertTrue(config.warnings().isEmpty(), config.warnings().toString());
		assertTrue(config.overrides().isEmpty());
		assertTrue(Files.exists(dir.resolve("primordial.json")));
		assertEquals("{\n  \"$schema\": \"./schema/levels.schema.json\"\n}\n", Files.readString(dir.resolve("levels.json")));
		assertTrue(Files.exists(dir.resolve("schema/levels.schema.json")));
		assertTrue(Files.exists(dir.resolve("schema/primordial.schema.json")));
	}

	@Test
	void presetChangesOnlyItsOwnValues() throws IOException {
		write("primordial", "{\"preset\": \"hardcore\"}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(Preset.HARDCORE, config.preset());
		assertEquals(0.05, config.levels().mobHealthPerLevel());
		assertEquals(30, config.player().playerHealthMax());
		assertEquals(40, config.levels().netherBase());
		assertTrue(config.overrides().isEmpty());
	}

	@Test
	void serverValuesWinOverThePreset() throws IOException {
		write("primordial", "{\"preset\": \"casual\"}");
		write("levels", "{\"mob_health_per_level\": 0.1, \"overworld_distance\": 30000}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.1, config.levels().mobHealthPerLevel());
		assertEquals(0.015, config.levels().mobDamagePerLevel());
		assertEquals(1, config.overrides().size(), "a value equal to the preset isn't an override");
		var override = config.overrides().getFirst();
		assertEquals("levels", override.file());
		assertEquals("mob_health_per_level", override.key());
		assertEquals(0.03, override.presetValue().getAsDouble());
	}

	@Test
	void badValuesFallBackToThePresetWithAWarning() throws IOException {
		write("levels", "{\"mob_health_per_level\": -1, \"zone_min_width\": 2.5, \"gray_mob_drops\": 1, \"typo_key\": 3}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(0.04, config.levels().mobHealthPerLevel());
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
		write("primordial", "{\"preset\": \"nightmare\", \"systems\": {\"seasons\": false, \"weather\": true}}");

		PrimordialConfig config = ConfigLoader.read(dir);

		assertEquals(10, config.player().playerHealthMin());
		assertEquals(Preset.STANDARD, config.preset());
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
	void builtInPresetsAreCompleteAndValid() throws IOException {
		for (var section : ConfigLoader.SECTIONS.entrySet()) {
			Set<String> keys = Arrays.stream(section.getValue().getRecordComponents()).map(ConfigLoader::key)
					.collect(Collectors.toSet());
			for (Preset preset : Preset.values()) {
				JsonObject values = ConfigLoader.builtIn(preset, section.getKey());
				assertTrue(keys.containsAll(values.keySet()), preset.id() + "/" + section.getKey() + " has keys the mod doesn't know: " + values.keySet());
				JsonObject layered = ConfigLoader.builtIn(Preset.STANDARD, section.getKey());
				values.entrySet().forEach(e -> layered.add(e.getKey(), e.getValue()));
				ConfigLoader.build(section.getValue(), layered);
			}
			assertEquals(keys, ConfigSchema.descriptions().getAsJsonObject(section.getKey()).keySet(),
					"every value needs a row on the Presets sheet");
		}
	}

	@Test
	void keysAreSnakeCase() {
		assertEquals("player_health_min", key(obujekuto.primordial.player.PlayerConfig.class, "playerHealthMin"));
		assertEquals("lapis_1", key(EnchantingConfig.class, "lapis1"));
		assertEquals("gray_per_10", key(LevelsConfig.class, "grayPer10"));
		assertEquals("depth_bonus_start_y", key(LevelsConfig.class, "depthBonusStartY"));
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
