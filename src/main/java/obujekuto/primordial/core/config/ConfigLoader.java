package obujekuto.primordial.core.config;

import obujekuto.primordial.item.ArmorStats;
import obujekuto.primordial.world.WorldConfig;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import obujekuto.primordial.core.config.PrimordialConfig.Preset;
import obujekuto.primordial.core.config.PrimordialConfig.Systems;
import obujekuto.primordial.enchanting.EnchantingConfig;
import obujekuto.primordial.hud.HudConfig;
import obujekuto.primordial.hud.ZoneNames;
import obujekuto.primordial.level.LevelsConfig;
import obujekuto.primordial.loot.LootConfig;
import obujekuto.primordial.player.PlayerConfig;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.RarityConfig;
import obujekuto.primordial.season.SeasonsConfig;
import obujekuto.primordial.temperature.TemperatureConfig;

/**
 * Loads config/primordial/ in three layers: built-in Standard defaults, then the chosen preset,
 * then the server's own files. Bad server values are skipped with a warning; the preset value stays.
 */
public final class ConfigLoader {
	public static final int CONFIG_VERSION = 1;
	public static final String MAIN_FILE = "primordial";
	public static final String ITEM_MODIFIERS = "item_modifiers";
	public static final String MOB_MODIFIERS = "mob_modifiers";
	public static final String ZONE_NAMES = "zone_names";
	public static final String INSULATION = "insulation";
	public static final String ARMOR = "armor";
	static final String DEFAULTS = "/data/primordial/defaults/";
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** Config file name -> record holding its values. Every system with a config file is listed here. */
	public static final Map<String, Class<? extends Record>> SECTIONS = sections();

	public record Override(String file, String key, JsonElement value, JsonElement presetValue) {
	}

	private ConfigLoader() {
	}

	private static Map<String, Class<? extends Record>> sections() {
		Map<String, Class<? extends Record>> sections = new LinkedHashMap<>();
		sections.put("player", PlayerConfig.class);
		sections.put("levels", LevelsConfig.class);
		sections.put("rarity", RarityConfig.class);
		sections.put("temperature", TemperatureConfig.class);
		sections.put("seasons", SeasonsConfig.class);
		sections.put("loot", LootConfig.class);
		sections.put("enchanting", EnchantingConfig.class);
		sections.put("hud", HudConfig.class);
		sections.put("world", WorldConfig.class);
		return sections;
	}

	/** Loads and makes current the config in {@code dir}, creating missing files and the schemas. */
	public static PrimordialConfig load(Path dir) throws IOException {
		PrimordialConfig config = read(dir);
		PrimordialConfig.set(config);
		return config;
	}

	static PrimordialConfig read(Path dir) throws IOException {
		Files.createDirectories(dir);
		List<String> warnings = new ArrayList<>();
		List<Override> overrides = new ArrayList<>();

		JsonObject main = readServerFile(dir, MAIN_FILE, warnings);
		if (main == null) {
			main = defaultMainFile();
			write(dir.resolve(MAIN_FILE + ".json"), main);
			obujekuto.primordial.Primordial.LOGGER.warn("First start: Primordial permanently changes this world (seasonal biomes, item and mob data)."
					+ " Keep a backup from before installing; removing the mod later is not supported.");
		}
		migrate(main, warnings);
		Preset preset = readPreset(main, warnings);
		Systems systems = readSystems(main, warnings);

		Map<Class<? extends Record>, Record> values = new LinkedHashMap<>();
		for (var section : SECTIONS.entrySet()) {
			String file = section.getKey();
			Class<? extends Record> type = section.getValue();
			JsonObject layered = builtIn(Preset.STANDARD, file);
			JsonObject presetLayer = builtIn(preset, file);
			presetLayer.entrySet().forEach(e -> layered.add(e.getKey(), e.getValue()));

			JsonObject server = readServerFile(dir, file, warnings);
			if (server == null) {
				server = new JsonObject();
				server.addProperty("$schema", schemaPath(file));
				write(dir.resolve(file + ".json"), server);
			}
			for (var entry : server.entrySet()) {
				String key = entry.getKey();
				if (key.equals("$schema")) {
					continue;
				}
				RecordComponent component = component(type, key);
				if (component == null) {
					warnings.add(file + ".json: unknown key '" + key + "', ignored");
					continue;
				}
				String problem = check(component, entry.getValue());
				if (problem != null) {
					warnings.add(file + ".json: '" + key + "' " + problem + "; using " + layered.get(key));
					continue;
				}
				if (!entry.getValue().equals(layered.get(key))) {
					overrides.add(new Override(file, key, entry.getValue(), layered.get(key)));
				}
				layered.add(key, entry.getValue());
			}
			values.put(type, build(type, layered));
		}
		Map<String, ModifierDefinition> itemModifiers = ModifierPoolLoader.load(dir, ITEM_MODIFIERS, "items", warnings);
		Map<String, ModifierDefinition> mobModifiers = ModifierPoolLoader.load(dir, MOB_MODIFIERS, "mobs", warnings);
		ZoneNames zoneNames = readZoneNames(dir, warnings);
		Map<String, Integer> insulation = readInsulation(dir, warnings);
		Map<String, ArmorStats.Stats> armor = readArmor(dir, warnings);
		ConfigSchema.write(dir.resolve("schema"));

		return new PrimordialConfig(preset, systems,
				(PlayerConfig) values.get(PlayerConfig.class),
				(LevelsConfig) values.get(LevelsConfig.class),
				(RarityConfig) values.get(RarityConfig.class),
				(TemperatureConfig) values.get(TemperatureConfig.class),
				(SeasonsConfig) values.get(SeasonsConfig.class),
				(LootConfig) values.get(LootConfig.class),
				(EnchantingConfig) values.get(EnchantingConfig.class),
				(HudConfig) values.get(HudConfig.class),
				(WorldConfig) values.get(WorldConfig.class),
				itemModifiers,
				mobModifiers,
				zoneNames,
				insulation,
				armor,
				List.copyOf(overrides), List.copyOf(warnings));
	}

	/** zone_names.json: the built-in word lists, each replaced whole by a valid list in the server's file. */
	private static ZoneNames readZoneNames(Path dir, List<String> warnings) throws IOException {
		JsonObject words;
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + ZONE_NAMES + ".json")) {
			words = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
		JsonObject server = readServerFile(dir, ZONE_NAMES, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(ZONE_NAMES));
			write(dir.resolve(ZONE_NAMES + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			if (entry.getKey().equals("$schema")) {
				continue;
			}
			if (!words.has(entry.getKey())) {
				warnings.add(ZONE_NAMES + ".json: unknown biome category '" + entry.getKey() + "', ignored");
			} else if (!entry.getValue().isJsonArray() || entry.getValue().getAsJsonArray().isEmpty()
					|| !entry.getValue().getAsJsonArray().asList().stream().allMatch(w -> w.isJsonPrimitive() && w.getAsJsonPrimitive().isString())) {
				warnings.add(ZONE_NAMES + ".json: '" + entry.getKey() + "' must be a list of words, easiest first; using the built-in list");
			} else {
				words.add(entry.getKey(), entry.getValue());
			}
		}
		Map<String, List<String>> lists = new LinkedHashMap<>();
		for (var entry : words.entrySet()) {
			lists.put(entry.getKey(), entry.getValue().getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList());
		}
		return new ZoneNames(lists);
	}

	/**
	 * insulation.json: insulation points per wearable item id. The server's file changes or adds items; a value
	 * that isn't a whole number from 0 is skipped with a warning.
	 */
	private static Map<String, Integer> readInsulation(Path dir, List<String> warnings) throws IOException {
		Map<String, Integer> points = new LinkedHashMap<>();
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + INSULATION + ".json")) {
			JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()
					.entrySet().forEach(entry -> points.put(entry.getKey(), entry.getValue().getAsInt()));
		}
		JsonObject server = readServerFile(dir, INSULATION, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(INSULATION));
			write(dir.resolve(INSULATION + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			if (entry.getKey().equals("$schema")) {
				continue;
			}
			if (isWholeNumber(entry.getValue()) && entry.getValue().getAsInt() >= 0) {
				points.put(entry.getKey(), entry.getValue().getAsInt());
			} else {
				warnings.add(INSULATION + ".json: '" + entry.getKey() + "' must be a whole number of points from 0, ignored");
			}
		}
		return Map.copyOf(points);
	}

	/**
	 * armor.json: armor, toughness and durability per armor item id. The server's file changes any of the three for
	 * an item, or adds an item with all three; a value out of range or an incomplete new item is skipped with a warning.
	 */
	private static Map<String, ArmorStats.Stats> readArmor(Path dir, List<String> warnings) throws IOException {
		Map<String, JsonObject> fields = new LinkedHashMap<>();
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + ARMOR + ".json")) {
			JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()
					.entrySet().forEach(entry -> fields.put(entry.getKey(), entry.getValue().getAsJsonObject()));
		}
		JsonObject server = readServerFile(dir, ARMOR, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(ARMOR));
			write(dir.resolve(ARMOR + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			String id = entry.getKey();
			if (id.equals("$schema")) {
				continue;
			}
			if (!entry.getValue().isJsonObject()) {
				warnings.add(ARMOR + ".json: '" + id + "' must be an object with armor, toughness and durability, ignored");
				continue;
			}
			JsonObject merged = fields.containsKey(id) ? fields.get(id).deepCopy() : new JsonObject();
			for (var field : entry.getValue().getAsJsonObject().entrySet()) {
				JsonElement value = field.getValue();
				boolean valid = switch (field.getKey()) {
					case "armor", "toughness" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() >= 0;
					case "durability" -> isWholeNumber(value) && value.getAsInt() >= 1;
					default -> false;
				};
				if (valid) {
					merged.add(field.getKey(), value);
				} else {
					warnings.add(ARMOR + ".json: '" + id + "." + field.getKey() + "' must be armor or toughness from 0, or durability from 1, ignored");
				}
			}
			if (merged.has("armor") && merged.has("toughness") && merged.has("durability")) {
				fields.put(id, merged);
			} else {
				warnings.add(ARMOR + ".json: '" + id + "' is a new item and needs armor, toughness and durability, ignored");
			}
		}
		Map<String, ArmorStats.Stats> armor = new LinkedHashMap<>();
		fields.forEach((id, value) -> armor.put(id, new ArmorStats.Stats(value.get("armor").getAsDouble(),
				value.get("toughness").getAsDouble(), value.get("durability").getAsInt())));
		return Map.copyOf(armor);
	}

	/** Upgrades primordial.json and the system files from older config versions. No migrations exist yet. */
	private static void migrate(JsonObject main, List<String> warnings) {
		JsonElement version = main.get("config_version");
		if (version == null) {
			return;
		}
		if (!isWholeNumber(version)) {
			warnings.add(MAIN_FILE + ".json: 'config_version' must be a whole number");
			return;
		}
		if (version.getAsInt() > CONFIG_VERSION) {
			warnings.add(MAIN_FILE + ".json: config_version " + version.getAsInt() + " is newer than this mod supports ("
					+ CONFIG_VERSION + "); some values may be ignored");
		}
	}

	private static Preset readPreset(JsonObject main, List<String> warnings) {
		JsonElement value = main.get("preset");
		if (value == null) {
			return Preset.STANDARD;
		}
		if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
			for (Preset preset : Preset.values()) {
				if (preset.id().equals(value.getAsString())) {
					return preset;
				}
			}
		}
		warnings.add(MAIN_FILE + ".json: 'preset' must be casual, standard or hardcore; using standard");
		return Preset.STANDARD;
	}

	private static Systems readSystems(JsonObject main, List<String> warnings) {
		JsonObject systems = defaultSystems();
		JsonElement value = main.get("systems");
		if (value != null && !value.isJsonObject()) {
			warnings.add(MAIN_FILE + ".json: 'systems' must be an object; all systems on");
		} else if (value != null) {
			for (var entry : value.getAsJsonObject().entrySet()) {
				if (!systems.has(entry.getKey())) {
					warnings.add(MAIN_FILE + ".json: unknown system '" + entry.getKey() + "', ignored");
				} else if (!isBoolean(entry.getValue())) {
					warnings.add(MAIN_FILE + ".json: system '" + entry.getKey() + "' must be true or false; keeping it on");
				} else {
					systems.add(entry.getKey(), entry.getValue());
				}
			}
		}
		return build(Systems.class, systems);
	}

	static JsonObject defaultMainFile() {
		JsonObject main = new JsonObject();
		main.addProperty("$schema", schemaPath(MAIN_FILE));
		main.addProperty("config_version", CONFIG_VERSION);
		main.addProperty("preset", Preset.STANDARD.id());
		main.add("systems", defaultSystems());
		return main;
	}

	private static JsonObject defaultSystems() {
		JsonObject systems = new JsonObject();
		for (RecordComponent component : Systems.class.getRecordComponents()) {
			systems.addProperty(component.getName(), true);
		}
		return systems;
	}

	/** Returns null when the file doesn't exist or can't be read; a broken file also adds a warning. */
	static JsonObject readServerFile(Path dir, String file, List<String> warnings) throws IOException {
		Path path = dir.resolve(file + ".json");
		if (!Files.exists(path)) {
			return null;
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			JsonElement json = JsonParser.parseReader(reader);
			if (json.isJsonObject()) {
				return json.getAsJsonObject();
			}
			warnings.add(file + ".json: must be a JSON object; the whole file is ignored");
		} catch (JsonParseException e) {
			warnings.add(file + ".json: not valid JSON (" + e.getMessage() + "); the whole file is ignored");
		}
		return new JsonObject();
	}

	/** The built-in values of one file for one preset. Standard has every key; the others only differences. */
	static JsonObject builtIn(Preset preset, String file) throws IOException {
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + preset.id() + "/" + file + ".json")) {
			if (stream == null) {
				return new JsonObject();
			}
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	static String schemaPath(String file) {
		return "./schema/" + file + ".schema.json";
	}

	/** JSON key of a record component: playerHealthMin -> player_health_min, lapis1 -> lapis_1. */
	public static String key(RecordComponent component) {
		String name = component.getName();
		StringBuilder key = new StringBuilder();
		for (int i = 0; i < name.length(); i++) {
			char c = name.charAt(i);
			boolean digitAfterLetter = Character.isDigit(c) && i > 0 && !Character.isDigit(name.charAt(i - 1));
			if (Character.isUpperCase(c) || digitAfterLetter) {
				key.append('_');
			}
			key.append(Character.toLowerCase(c));
		}
		return key.toString();
	}

	private static RecordComponent component(Class<? extends Record> type, String key) {
		for (RecordComponent component : type.getRecordComponents()) {
			if (key(component).equals(key)) {
				return component;
			}
		}
		return null;
	}

	/** Returns why the value can't be used, or null when it's fine. */
	static String check(RecordComponent component, JsonElement value) {
		Class<?> type = component.getType();
		if (type.isEnum()) {
			boolean known = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
					&& enumNames(type).contains(value.getAsString());
			return known ? null : "must be one of " + String.join(", ", enumNames(type));
		}
		if (type == boolean.class) {
			return isBoolean(value) ? null : "must be true or false";
		}
		boolean number = value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
		if (type == int.class && !isWholeNumber(value)) {
			return "must be a whole number";
		}
		if (type == double.class && !number) {
			return "must be a number";
		}
		Range range = component.getAnnotation(Range.class);
		if (range != null && (value.getAsDouble() < range.min() || value.getAsDouble() > range.max())) {
			return "must be between " + format(range.min()) + " and " + format(range.max());
		}
		return null;
	}

	/** Config spelling of an enum's constants: lowercase. */
	static List<String> enumNames(Class<?> type) {
		return java.util.Arrays.stream(type.getEnumConstants()).map(c -> ((Enum<?>) c).name().toLowerCase(java.util.Locale.ROOT)).toList();
	}

	private static boolean isBoolean(JsonElement value) {
		return value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
	}

	private static boolean isWholeNumber(JsonElement value) {
		if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			return false;
		}
		double number = value.getAsDouble();
		return number == Math.rint(number) && Math.abs(number) <= Integer.MAX_VALUE;
	}

	static String format(double number) {
		return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
	}

	/** Builds the record from fully layered values. A missing or bad built-in value is a bug in the mod. */
	static <T extends Record> T build(Class<T> type, JsonObject values) {
		RecordComponent[] components = type.getRecordComponents();
		Object[] arguments = new Object[components.length];
		Class<?>[] types = new Class<?>[components.length];
		for (int i = 0; i < components.length; i++) {
			RecordComponent component = components[i];
			JsonElement value = values.get(key(component));
			if (value == null || check(component, value) != null) {
				throw new IllegalStateException("Built-in config value '" + key(component) + "' of " + type.getSimpleName()
						+ " is " + (value == null ? "missing" : "invalid: " + check(component, value)));
			}
			types[i] = component.getType();
			arguments[i] = component.getType().isEnum()
					? component.getType().getEnumConstants()[enumNames(component.getType()).indexOf(value.getAsString())]
					: switch (component.getType().getName()) {
						case "int" -> value.getAsInt();
						case "double" -> value.getAsDouble();
						case "boolean" -> value.getAsBoolean();
						default -> throw new IllegalStateException("Unsupported config type " + component.getType());
					};
		}
		try {
			return type.getDeclaredConstructor(types).newInstance(arguments);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Can't create " + type.getSimpleName(), e);
		}
	}

	static void write(Path path, JsonElement json) throws IOException {
		Files.writeString(path, GSON.toJson(json) + "\n", StandardCharsets.UTF_8);
	}
}
