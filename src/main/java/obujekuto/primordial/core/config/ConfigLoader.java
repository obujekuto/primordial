package obujekuto.primordial.core.config;

import obujekuto.primordial.item.GearStats;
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
import java.util.stream.Stream;
import obujekuto.primordial.core.config.PrimordialConfig.Systems;
import obujekuto.primordial.enchanting.EnchantingConfig;
import obujekuto.primordial.hud.HudConfig;
import obujekuto.primordial.mob.CombatConfig;
import obujekuto.primordial.mob.DamageTarget;
import obujekuto.primordial.mob.DangerConfig;
import obujekuto.primordial.loot.LootConfig;
import obujekuto.primordial.player.PlayerConfig;
import obujekuto.primordial.rarity.MobModifier;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.RarityConfig;
import obujekuto.primordial.season.SeasonsConfig;
import obujekuto.primordial.temperature.TemperatureConfig;
import obujekuto.primordial.brewing.BrewingConfig;
import obujekuto.primordial.brewing.PotionValues;
import obujekuto.primordial.food.FoodValues;
import obujekuto.primordial.quest.QuestConfig;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.patrol.PatrolMember;
import obujekuto.primordial.patrol.PatrolsConfig;
import obujekuto.primordial.temperature.HeatSource;

/**
 * Loads config/primordial/ in two layers: the built-in defaults, then the server's own files. Bad server values are
 * skipped with a warning; the default stays.
 */
public final class ConfigLoader {
	public static final int CONFIG_VERSION = 1;
	public static final String MAIN_FILE = "primordial";
	public static final String ITEM_MODIFIERS = "item_modifiers";
	public static final String MOB_MODIFIERS = "mob_modifiers";
	public static final String VANILLA_ENCHANTS = "vanilla_enchants";
	public static final String INSULATION = "insulation";
	public static final String ARMOR = "armor";
	public static final String BIOMES = "biomes";
	public static final String CHEST_DANGER = "chest_danger";
	public static final String ENCHANTABILITY = "enchantability";
	public static final String QUEST_POOL = "quest_pool";
	public static final String FOOD = "food";
	public static final String HEAT_SOURCES = "heat_sources";
	public static final String PATROL_MEMBERS = "patrol_members";
	public static final String DAMAGE_TARGETS = "damage_targets";
	public static final String POTIONS = "potions";
	static final String DEFAULTS = "/data/primordial/defaults/";
	static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** Config file name -> record holding its values. Every system with a config file is listed here. */
	public static final Map<String, Class<? extends Record>> SECTIONS = sections();

	public record Override(String file, String key, JsonElement value, JsonElement defaultValue) {
	}

	private ConfigLoader() {
	}

	private static Map<String, Class<? extends Record>> sections() {
		Map<String, Class<? extends Record>> sections = new LinkedHashMap<>();
		sections.put("danger", DangerConfig.class);
		sections.put("player", PlayerConfig.class);
		sections.put("combat", CombatConfig.class);
		sections.put("rarity", RarityConfig.class);
		sections.put("temperature", TemperatureConfig.class);
		sections.put("seasons", SeasonsConfig.class);
		sections.put("loot", LootConfig.class);
		sections.put("enchanting", EnchantingConfig.class);
		sections.put("hud", HudConfig.class);
		sections.put("world", WorldConfig.class);
		sections.put("quests", QuestConfig.class);
		sections.put("patrols", PatrolsConfig.class);
		sections.put("brewing", BrewingConfig.class);
		return sections;
	}

	/** Loads and makes current the config in {@code dir}, creating missing files and the schemas. */
	public static PrimordialConfig load(Path dir) throws IOException {
		PrimordialConfig config = read(dir);
		PrimordialConfig.set(config);
		return config;
	}

	/** Writes one value to the server's own file, keeping the rest of it, and loads the config again. Refuses to touch a broken file. */
	public static PrimordialConfig change(Path dir, String file, String key, JsonElement value) throws IOException {
		List<String> problems = new ArrayList<>();
		JsonObject server = readServerFile(dir, file, problems);
		if (!problems.isEmpty()) {
			throw new IOException(problems.getFirst());
		}
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(file));
		}
		server.add(key, value);
		write(dir.resolve(file + ".json"), server);
		return load(dir);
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
		Systems systems = readSystems(main, warnings);

		Map<Class<? extends Record>, Record> values = new LinkedHashMap<>();
		for (var section : SECTIONS.entrySet()) {
			String file = section.getKey();
			Class<? extends Record> type = section.getValue();
			JsonObject layered = builtIn(file);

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
		Map<String, ModifierDefinition> itemModifiers = ModifierPoolLoader.items(dir, ITEM_MODIFIERS, warnings);
		Map<String, MobModifier> mobModifiers = ModifierPoolLoader.mobs(dir, MOB_MODIFIERS, warnings);
		Map<String, ModifierDefinition> vanillaEnchants = ModifierPoolLoader.items(dir, VANILLA_ENCHANTS, warnings);
		Map<String, Integer> insulation = readInsulation(dir, warnings);
		Map<String, Double> biomes = readNumbers(dir, BIOMES, -100, 100, warnings);
		Map<String, Double> chestDanger = readNumbers(dir, CHEST_DANGER, 0, 1, warnings);
		Map<String, Double> enchantability = readNumbers(dir, ENCHANTABILITY, 1, 1000, warnings);
		Map<String, GearStats.Stats> armor = readArmor(dir, warnings);
		Map<String, QuestTask> questPool = readQuestPool(dir, warnings);
		Map<String, FoodValues> food = readFood(dir, warnings);
		Map<String, HeatSource> heatSources = readHeatSources(dir, warnings);
		Map<String, PatrolMember> patrolMembers = readPatrolMembers(dir, warnings);
		Map<String, DamageTarget> damageTargets = readDamageTargets(dir, warnings);
		Map<String, PotionValues> potions = readPotions(dir, warnings);
		ConfigSchema.write(dir.resolve("schema"));

		return new PrimordialConfig(systems,
				(PlayerConfig) values.get(PlayerConfig.class),
				(DangerConfig) values.get(DangerConfig.class),
				(CombatConfig) values.get(CombatConfig.class),
				(RarityConfig) values.get(RarityConfig.class),
				(TemperatureConfig) values.get(TemperatureConfig.class),
				(SeasonsConfig) values.get(SeasonsConfig.class),
				(LootConfig) values.get(LootConfig.class),
				(EnchantingConfig) values.get(EnchantingConfig.class),
				(HudConfig) values.get(HudConfig.class),
				(WorldConfig) values.get(WorldConfig.class),
				(QuestConfig) values.get(QuestConfig.class),
				(PatrolsConfig) values.get(PatrolsConfig.class),
				(BrewingConfig) values.get(BrewingConfig.class),
				itemModifiers,
				mobModifiers,
				vanillaEnchants,
				insulation,
				biomes,
				chestDanger,
				enchantability,
				armor,
				questPool,
				food,
				heatSources,
				patrolMembers,
				damageTargets,
				potions,
				List.copyOf(overrides), List.copyOf(warnings));
	}

	/**
	 * insulation.json: insulation points per wearable item id; negative points shield from heat. The server's file
	 * changes or adds items; a value that isn't a whole number is skipped with a warning.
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
			if (isWholeNumber(entry.getValue())) {
				points.put(entry.getKey(), entry.getValue().getAsInt());
			} else {
				warnings.add(INSULATION + ".json: '" + entry.getKey() + "' must be a whole number of points, ignored");
			}
		}
		return Map.copyOf(points);
	}

	/**
	 * A file of one number per id (biomes.json, chest_danger.json, enchantability.json). The server's file changes or adds ids; a value that
	 * isn't a number from {@code min} to {@code max} is skipped with a warning.
	 */
	private static Map<String, Double> readNumbers(Path dir, String file, double min, double max, List<String> warnings) throws IOException {
		Map<String, Double> numbers = new LinkedHashMap<>();
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + file + ".json")) {
			JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()
					.entrySet().forEach(entry -> numbers.put(entry.getKey(), entry.getValue().getAsDouble()));
		}
		JsonObject server = readServerFile(dir, file, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(file));
			write(dir.resolve(file + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			if (entry.getKey().equals("$schema")) {
				continue;
			}
			if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isNumber()
					&& entry.getValue().getAsDouble() >= min && entry.getValue().getAsDouble() <= max) {
				numbers.put(entry.getKey(), entry.getValue().getAsDouble());
			} else {
				warnings.add(file + ".json: '" + entry.getKey() + "' must be a number from " + min + " to " + max + ", ignored");
			}
		}
		return Map.copyOf(numbers);
	}

	/**
	 * armor.json: armor, toughness and durability per armor item id. The server's file changes any of the three for
	 * an item, or adds an item with all three; a value out of range or an incomplete new item is skipped with a warning.
	 */
	private static Map<String, GearStats.Stats> readArmor(Path dir, List<String> warnings) throws IOException {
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
		Map<String, GearStats.Stats> armor = new LinkedHashMap<>();
		fields.forEach((id, value) -> armor.put(id, new GearStats.Stats(value.get("armor").getAsDouble(),
				value.get("toughness").getAsDouble(), value.get("durability").getAsInt())));
		return Map.copyOf(armor);
	}

	/** Reads one of the id-keyed object files (quest_pool.json, food.json): the built-in entries, then the server's, field by field. */
	private static Map<String, JsonObject> readEntries(Path dir, String file, List<String> warnings) throws IOException {
		Map<String, JsonObject> entries = new LinkedHashMap<>();
		builtIn(file).entrySet().forEach(entry -> entries.put(entry.getKey(), entry.getValue().getAsJsonObject()));
		JsonObject server = readServerFile(dir, file, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", schemaPath(file));
			write(dir.resolve(file + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			if (entry.getKey().equals("$schema")) {
				continue;
			}
			if (!entry.getValue().isJsonObject()) {
				warnings.add(file + ".json: '" + entry.getKey() + "' must be an object, ignored");
				continue;
			}
			JsonObject merged = entries.containsKey(entry.getKey()) ? entries.get(entry.getKey()).deepCopy() : new JsonObject();
			entry.getValue().getAsJsonObject().entrySet().forEach(field -> merged.add(field.getKey(), field.getValue()));
			entries.put(entry.getKey(), merged);
		}
		return entries;
	}

	/**
	 * quest_pool.json: the tasks each villager profession gives, by task id. The server's file changes fields of a task
	 * or adds tasks; a task with a missing or bad field is skipped with a warning.
	 */
	private static Map<String, QuestTask> readQuestPool(Path dir, List<String> warnings) throws IOException {
		Map<String, QuestTask> pool = new LinkedHashMap<>();
		for (var entry : readEntries(dir, QUEST_POOL, warnings).entrySet()) {
			JsonObject task = entry.getValue();
			try {
				String typeName = task.get("type").getAsString();
				QuestTask.Type type = java.util.Arrays.stream(QuestTask.Type.values()).filter(t -> t.key().equals(typeName)).findFirst()
						.orElseThrow(() -> new IllegalArgumentException("unknown type '" + typeName + "'"));
				// a choice is a list of ids, or one string with ids joined by +
				List<List<String>> choices = new ArrayList<>();
				task.getAsJsonArray("targets").forEach(choice -> {
					List<String> ids = new ArrayList<>();
					if (choice.isJsonArray()) {
						choice.getAsJsonArray().forEach(id -> ids.add(id.getAsString()));
					} else {
						ids.addAll(List.of(choice.getAsString().split("\\+")));
					}
					choices.add(List.copyOf(ids));
				});
				// one count for the whole task, or a list with one per choice
				List<Integer> counts = task.get("count").isJsonArray()
						? task.getAsJsonArray("count").asList().stream().map(com.google.gson.JsonElement::getAsInt).toList()
						: List.of(task.get("count").getAsInt());
				int picks = task.has("picks") ? task.get("picks").getAsInt() : 0;
				if (choices.isEmpty() || choices.stream().anyMatch(List::isEmpty) || counts.stream().anyMatch(count -> count < 1)) {
					throw new IllegalArgumentException("needs targets and a count from 1");
				}
				if (counts.size() != 1 && counts.size() != choices.size()) {
					throw new IllegalArgumentException("'count' must be one number, or a list with one per choice");
				}
				if (task.get("chance").getAsDouble() < 0) {
					throw new IllegalArgumentException("'chance' must be 0 or more");
				}
				if (picks < 0 || picks > choices.size()) {
					throw new IllegalArgumentException("'picks' must be from 0 to the number of choices");
				}
				if (type == QuestTask.Type.KILL_BOW_DISTANCE && !task.get("with").getAsString().matches("\\d+")) {
					throw new IllegalArgumentException("'with' must be the shortest distance in blocks");
				}
				if (type == QuestTask.Type.REACH_Y && !choices.stream().flatMap(List::stream).allMatch(y -> y.matches("-?\\d+"))) {
					throw new IllegalArgumentException("targets must be Y levels");
				}
				if (type == QuestTask.Type.ENCHANT && task.has("with") && !task.get("with").getAsString().matches("\\d*")) {
					throw new IllegalArgumentException("'with' must be the fewest levels to spend");
				}
				if (type == QuestTask.Type.SPLASH && (!task.has("with") || task.get("with").getAsString().isEmpty())) {
					throw new IllegalArgumentException("needs 'with', the mob to hit");
				}
				pool.put(entry.getKey(), new QuestTask(task.get("profession").getAsString(), type, List.copyOf(choices), picks,
						task.has("with") ? task.get("with").getAsString() : "", task.get("chance").getAsDouble(), counts,
						task.get("reward").getAsDouble(), task.get("text").getAsString(),
						task.has("story") ? task.get("story").getAsString() : ""));
			} catch (RuntimeException e) {
				warnings.add(QUEST_POOL + ".json: '" + entry.getKey() + "' " + (e.getMessage() == null ? "is missing a field" : e.getMessage()) + ", ignored");
			}
		}
		return Map.copyOf(pool);
	}

	/** food.json: nutrition, saturation and regen_seconds per food item id; a food with a missing or bad field is skipped with a warning. */
	private static Map<String, FoodValues> readFood(Path dir, List<String> warnings) throws IOException {
		Map<String, FoodValues> food = new LinkedHashMap<>();
		for (var entry : readEntries(dir, FOOD, warnings).entrySet()) {
			JsonObject values = entry.getValue();
			if (isWholeNumber(values.get("nutrition")) && values.get("nutrition").getAsInt() >= 0 && values.has("saturation")
					&& values.get("saturation").getAsDouble() >= 0 && isWholeNumber(values.get("regen_seconds"))) {
				food.put(entry.getKey(), new FoodValues(values.get("nutrition").getAsInt(), values.get("saturation").getAsDouble(),
						values.get("regen_seconds").getAsInt()));
			} else {
				warnings.add(FOOD + ".json: '" + entry.getKey() + "' needs nutrition, saturation and regen_seconds from 0, ignored");
			}
		}
		return Map.copyOf(food);
	}

	/**
	 * potions.json: recipe, length, strengths and cooldown per potion. The server's file changes fields of the built-in
	 * potions; one with a bad field keeps its built-in entry, with a warning.
	 */
	private static Map<String, PotionValues> readPotions(Path dir, List<String> warnings) throws IOException {
		Map<String, PotionValues> potions = new LinkedHashMap<>();
		builtIn(POTIONS).entrySet().forEach(entry -> potions.put(entry.getKey(), potion(entry.getValue().getAsJsonObject())));
		for (var entry : readEntries(dir, POTIONS, warnings).entrySet()) {
			PotionValues builtIn = potions.get(entry.getKey());
			if (builtIn == null) {
				warnings.add(POTIONS + ".json: unknown potion '" + entry.getKey() + "', ignored");
				continue;
			}
			try {
				PotionValues values = potion(entry.getValue());
				if (values.strengths().size() != builtIn.strengths().size() || values.strengths().stream().anyMatch(strength -> strength <= 0)) {
					throw new IllegalArgumentException("needs " + builtIn.strengths().size() + " strengths above 0");
				}
				if (values.cooldownSeconds() < 0) {
					throw new IllegalArgumentException("'cooldown_seconds' must be 0 or more");
				}
				if (!values.ingredient().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
					throw new IllegalArgumentException("'ingredient' must be an item id");
				}
				potions.put(entry.getKey(), values);
			} catch (RuntimeException e) {
				warnings.add(POTIONS + ".json: '" + entry.getKey() + "' " + e.getMessage() + "; using the built-in values");
			}
		}
		return Map.copyOf(potions);
	}

	private static PotionValues potion(JsonObject values) {
		return new PotionValues(values.get("ingredient").getAsString(),
				values.getAsJsonArray("from").asList().stream().map(JsonElement::getAsString).toList(),
				PotionValues.Length.valueOf(values.get("length").getAsString().toUpperCase(java.util.Locale.ROOT)),
				values.getAsJsonArray("strengths").asList().stream().map(JsonElement::getAsDouble).toList(), values.get("cooldown_seconds").getAsDouble());
	}

	/** heat_sources.json: warmth (°C) and reach (blocks) per block id; an entry with a missing or bad field is skipped with a warning. */
	private static Map<String, HeatSource> readHeatSources(Path dir, List<String> warnings) throws IOException {
		Map<String, HeatSource> sources = new LinkedHashMap<>();
		for (var entry : readEntries(dir, HEAT_SOURCES, warnings).entrySet()) {
			JsonObject values = entry.getValue();
			if (values.has("warmth") && values.get("warmth").getAsDouble() >= 0 && isWholeNumber(values.get("reach")) && values.get("reach").getAsInt() >= 1) {
				sources.put(entry.getKey(), new HeatSource(values.get("warmth").getAsDouble(), values.get("reach").getAsInt()));
			} else {
				warnings.add(HEAT_SOURCES + ".json: '" + entry.getKey() + "' needs warmth from 0 and reach from 1, ignored");
			}
		}
		return Map.copyOf(sources);
	}

	/** patrol_members.json: weight, max, from_danger and from_size per mob id; an entry with a missing or bad field is skipped with a warning. */
	private static Map<String, PatrolMember> readPatrolMembers(Path dir, List<String> warnings) throws IOException {
		Map<String, PatrolMember> members = new LinkedHashMap<>();
		for (var entry : readEntries(dir, PATROL_MEMBERS, warnings).entrySet()) {
			JsonObject values = entry.getValue();
			if (isWholeNumber(values.get("weight")) && values.get("weight").getAsInt() >= 0 && isWholeNumber(values.get("max"))
					&& values.get("max").getAsInt() >= 0 && values.has("from_danger") && values.get("from_danger").getAsDouble() >= 0
					&& values.get("from_danger").getAsDouble() <= 1 && isWholeNumber(values.get("from_size"))) {
				members.put(entry.getKey(), new PatrolMember(values.get("weight").getAsInt(), values.get("max").getAsInt(),
						values.get("from_danger").getAsDouble(), values.get("from_size").getAsInt()));
			} else {
				warnings.add(PATROL_MEMBERS + ".json: '" + entry.getKey() + "' needs weight and max from 0, from_danger from 0 to 1 and from_size, ignored");
			}
		}
		return Map.copyOf(members);
	}

	/** damage_targets.json: melee_target, ranged_target and ranged_hit per mob id; an entry with a missing or bad field is skipped with a warning. */
	private static Map<String, DamageTarget> readDamageTargets(Path dir, List<String> warnings) throws IOException {
		Map<String, DamageTarget> targets = new LinkedHashMap<>();
		for (var entry : readEntries(dir, DAMAGE_TARGETS, warnings).entrySet()) {
			JsonObject values = entry.getValue();
			if (Stream.of("melee_target", "ranged_target", "ranged_hit").allMatch(field -> values.has(field) && values.get(field).getAsDouble() >= 0)) {
				targets.put(entry.getKey(), new DamageTarget(values.get("melee_target").getAsDouble(), values.get("ranged_target").getAsDouble(),
						values.get("ranged_hit").getAsDouble()));
			} else {
				warnings.add(DAMAGE_TARGETS + ".json: '" + entry.getKey() + "' needs melee_target, ranged_target and ranged_hit from 0, ignored");
			}
		}
		return Map.copyOf(targets);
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

	/** The built-in values of one file. */
	static JsonObject builtIn(String file) throws IOException {
		try (InputStream stream = ConfigLoader.class.getResourceAsStream(DEFAULTS + file + ".json")) {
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
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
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
