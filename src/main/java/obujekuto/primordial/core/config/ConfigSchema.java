package obujekuto.primordial.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import obujekuto.primordial.core.config.PrimordialConfig.Systems;

/**
 * Writes a JSON Schema per config file, built from the config records, their {@link Range}s and the
 * setting names exported from modifiers.xlsx. Editors use them for descriptions, ranges and autocomplete.
 */
public final class ConfigSchema {
	private ConfigSchema() {
	}

	public static void write(Path dir) throws IOException {
		Files.createDirectories(dir);
		// a removed config file's schema would otherwise linger and show in the config editor
		try (var old = Files.newDirectoryStream(dir, "*.schema.json")) {
			for (Path file : old) {
				Files.delete(file);
			}
		}
		JsonObject descriptions = descriptions();
		for (var section : ConfigLoader.SECTIONS.entrySet()) {
			String file = section.getKey();
			JsonObject fileDescriptions = descriptions.has(file) ? descriptions.getAsJsonObject(file) : new JsonObject();
			ConfigLoader.write(dir.resolve(file + ".schema.json"), section(file, section.getValue(), fileDescriptions));
		}
		ConfigLoader.write(dir.resolve(ConfigLoader.MAIN_FILE + ".schema.json"), main());
		JsonObject insulation = type("object");
		insulation.add("properties", new JsonObject());
		insulation.getAsJsonObject("properties").add("$schema", type("string"));
		JsonObject points = type("integer");
		points.addProperty("description", "Insulation points of this item when worn; negative points shield from heat");
		insulation.add("additionalProperties", points);
		JsonObject insulationDefaults = builtInFile(ConfigLoader.INSULATION);
		insulationDefaults.remove("$schema");
		insulation.add("default", insulationDefaults);
		ConfigLoader.write(dir.resolve(ConfigLoader.INSULATION + ".schema.json"), insulation);
		writeNumbers(dir, ConfigLoader.BIOMES, -100, 100, "Environment temperature of this biome before season, time of day and weather");
		writeNumbers(dir, ConfigLoader.CHEST_DANGER, 0, 1, "How dangerous the structure is: better loot in chests whose loot table id starts with this. The longest match counts");
		writeNumbers(dir, ConfigLoader.ENCHANTABILITY, 1, 1000, "More ranks for the same price from the enchanting table (table_enchantability_bonus per point), and better enchantments in chests, where only every 4 points count. Needs a restart");
		JsonObject armor = type("object");
		armor.add("properties", new JsonObject());
		armor.getAsJsonObject("properties").add("$schema", type("string"));
		JsonObject stats = type("object");
		JsonObject statFields = new JsonObject();
		for (String field : new String[] {"armor", "toughness", "durability"}) {
			JsonObject number = type(field.equals("durability") ? "integer" : "number");
			number.addProperty("minimum", field.equals("durability") ? 1 : 0);
			statFields.add(field, number);
		}
		stats.add("properties", statFields);
		stats.addProperty("additionalProperties", false);
		stats.addProperty("description", "Armor points, armor toughness and durability of this item");
		armor.add("additionalProperties", stats);
		JsonObject armorDefaults = builtInFile(ConfigLoader.ARMOR);
		armor.add("default", armorDefaults);
		ConfigLoader.write(dir.resolve(ConfigLoader.ARMOR + ".schema.json"), armor);
		JsonObject task = type("object");
		JsonObject taskFields = new JsonObject();
		taskFields.add("profession", type("string"));
		JsonObject taskType = type("string");
		JsonArray taskTypes = new JsonArray();
		for (obujekuto.primordial.quest.QuestTask.Type value : obujekuto.primordial.quest.QuestTask.Type.values()) {
			taskTypes.add(value.key());
		}
		taskType.add("enum", taskTypes);
		taskFields.add("type", taskType);
		JsonObject choice = type("array");
		choice.add("items", type("string"));
		JsonObject targets = type("array");
		targets.add("items", choice);
		targets.addProperty("description", "Choices of ids that count (entity types, items, #tags, blocks, biomes, structures, effects, sheep colors or Y levels, by type);"
				+ " the ids of one choice count as one target");
		taskFields.add("targets", targets);
		JsonObject picks = type("integer");
		picks.addProperty("minimum", 0);
		picks.addProperty("description", "How many choices one Quest Book asks for, picked when it's made; 0 = any target counts");
		taskFields.add("picks", picks);
		JsonObject with = type("string");
		with.addProperty("description", "A condition: splash: the mob to hit; enchant: the fewest levels; kill_bow_distance: the fewest blocks;"
				+ " kill: captain, untamed, killer, rare, epic or legendary; break/fish: winter or raining; endure: cold or hot;"
				+ " destroy: natural; swim_distance: an effect");
		taskFields.add("with", with);
		JsonObject chance = type("number");
		chance.addProperty("minimum", 0);
		chance.addProperty("description", "How likely a book holds this task, against the others of its profession and difficulty (Easy: reward under 3,"
				+ " Medium: under 5, Hard: the rest) and, for Hard ones, the special tasks of profession any; 0 = never");
		taskFields.add("chance", chance);
		JsonObject count = new JsonObject();
		JsonArray countTypes = new JsonArray();
		countTypes.add("integer");
		countTypes.add("array");
		count.add("type", countTypes);
		count.add("items", type("integer"));
		count.addProperty("description", "How many in all, or a list with one count per choice: every picked choice is then its own objective");
		taskFields.add("count", count);
		taskFields.add("reward", type("number"));
		taskFields.add("text", type("string"));
		JsonObject story = type("string");
		story.addProperty("description", "The villager's words at the top of the book's page, up to 170 letters; {target} becomes the target's name");
		taskFields.add("story", story);
		task.add("properties", taskFields);
		write(dir, ConfigLoader.QUEST_POOL, task);
		JsonObject food = type("object");
		JsonObject foodFields = new JsonObject();
		foodFields.add("nutrition", type("integer"));
		foodFields.add("saturation", type("number"));
		foodFields.add("regen_seconds", type("integer"));
		food.add("properties", foodFields);
		food.addProperty("additionalProperties", false);
		write(dir, ConfigLoader.FOOD, food);
		JsonObject potion = type("object");
		JsonObject potionFields = new JsonObject();
		potionFields.add("ingredient", type("string"));
		JsonObject from = type("array");
		from.add("items", type("string"));
		potionFields.add("from", from);
		JsonObject length = type("string");
		JsonArray lengths = new JsonArray();
		ConfigLoader.enumNames(obujekuto.primordial.brewing.PotionValues.Length.class).forEach(lengths::add);
		length.add("enum", lengths);
		potionFields.add("length", length);
		JsonObject strengths = type("array");
		strengths.add("items", type("number"));
		potionFields.add("strengths", strengths);
		potionFields.add("cooldown_seconds", type("number"));
		potion.add("properties", potionFields);
		potion.addProperty("additionalProperties", false);
		potion.addProperty("description", "Ingredient, what it is brewed from (water, or other potions), length (brewing.json has the times), strength at ranks I to III"
				+ " and cooldown. New ingredients need /reload");
		write(dir, ConfigLoader.POTIONS, potion);
		JsonObject heat = type("object");
		JsonObject heatFields = new JsonObject();
		heatFields.add("warmth", type("number"));
		heatFields.add("reach", type("integer"));
		heat.add("properties", heatFields);
		heat.addProperty("additionalProperties", false);
		heat.addProperty("description", "°C this lit block adds next to it, fading to nothing at its reach in blocks");
		write(dir, ConfigLoader.HEAT_SOURCES, heat);
		JsonObject member = type("object");
		JsonObject memberFields = new JsonObject();
		memberFields.add("weight", type("integer"));
		memberFields.add("max", type("integer"));
		memberFields.add("from_danger", type("number"));
		memberFields.add("from_size", type("integer"));
		member.add("properties", memberFields);
		member.addProperty("additionalProperties", false);
		member.addProperty("description", "Draw weight, most per patrol (0 = no cap), lowest danger (0 to 1) and patrol size this mob joins at");
		write(dir, ConfigLoader.PATROL_MEMBERS, member);
		JsonObject damage = type("object");
		JsonObject damageFields = new JsonObject();
		damageFields.add("melee_target", type("number"));
		damageFields.add("ranged_target", type("number"));
		damageFields.add("ranged_hit", type("number"));
		damage.add("properties", damageFields);
		damage.addProperty("additionalProperties", false);
		damage.addProperty("description", "The melee hit and shot this mob is evened out toward as its rarity rises (0 = keeps its own damage), and what its shot does now, before difficulty");
		write(dir, ConfigLoader.DAMAGE_TARGETS, damage);
		ConfigLoader.write(dir.resolve(ConfigLoader.ITEM_MODIFIERS + ".schema.json"), ModifierPoolLoader.schema(ConfigLoader.ITEM_MODIFIERS, "items"));
		ConfigLoader.write(dir.resolve(ConfigLoader.MOB_MODIFIERS + ".schema.json"), ModifierPoolLoader.schema(ConfigLoader.MOB_MODIFIERS, "mobs"));
		ConfigLoader.write(dir.resolve(ConfigLoader.VANILLA_ENCHANTS + ".schema.json"), ModifierPoolLoader.schema(ConfigLoader.VANILLA_ENCHANTS, "items"));
	}

	/** Writes the schema of an id-keyed file whose entries all look like {@code entry}. */
	private static void write(Path dir, String file, JsonObject entry) throws IOException {
		JsonObject schema = type("object");
		schema.add("properties", new JsonObject());
		schema.getAsJsonObject("properties").add("$schema", type("string"));
		schema.add("additionalProperties", entry);
		schema.add("default", builtInFile(file));
		ConfigLoader.write(dir.resolve(file + ".schema.json"), schema);
	}

	static JsonObject section(String file, Class<? extends Record> type, JsonObject descriptions) throws IOException {
		JsonObject defaults = ConfigLoader.builtIn(file);
		JsonObject properties = new JsonObject();
		properties.add("$schema", type("string"));
		for (RecordComponent component : type.getRecordComponents()) {
			String key = ConfigLoader.key(component);
			JsonObject property = type(switch (component.getType().getName()) {
				case "int" -> "integer";
				case "double" -> "number";
				case "boolean" -> "boolean";
				default -> "string";
			});
			if (component.getType().isEnum()) {
				JsonArray names = new JsonArray();
				ConfigLoader.enumNames(component.getType()).forEach(names::add);
				property.add("enum", names);
			}
			Range range = component.getAnnotation(Range.class);
			if (range != null) {
				property.addProperty("minimum", number(range.min()));
				property.addProperty("maximum", number(range.max()));
			}
			if (descriptions.has(key)) {
				JsonObject description = descriptions.getAsJsonObject(key);
				String text = description.get("name").getAsString() + " (" + description.get("unit").getAsString() + ")";
				if (description.has("notes")) {
					text += ". " + description.get("notes").getAsString();
				}
				property.addProperty("description", text);
			}
			property.add("default", defaults.get(key));
			properties.add(key, property);
		}
		return root(properties);
	}

	static JsonObject main() {
		JsonObject properties = new JsonObject();
		properties.add("$schema", type("string"));
		JsonObject version = type("integer");
		version.addProperty("minimum", 1);
		properties.add("config_version", version);
		JsonObject systems = new JsonObject();
		for (RecordComponent component : Systems.class.getRecordComponents()) {
			JsonObject system = type("boolean");
			system.addProperty("default", true);
			systems.add(component.getName(), system);
		}
		properties.add("systems", object(systems));
		return root(properties);
	}

	static JsonObject root(JsonObject properties) {
		JsonObject schema = new JsonObject();
		schema.addProperty("$schema", "https://json-schema.org/draft/2020-12/schema");
		schema.asMap().putAll(object(properties).asMap());
		return schema;
	}

	static JsonObject object(JsonObject properties) {
		JsonObject schema = new JsonObject();
		schema.addProperty("type", "object");
		schema.add("properties", properties);
		schema.addProperty("additionalProperties", false);
		return schema;
	}

	private static Number number(double value) {
		return value == Math.rint(value) ? (Number) (long) value : (Number) value;
	}

	static JsonObject type(String type) {
		JsonObject object = new JsonObject();
		object.addProperty("type", type);
		return object;
	}

	static JsonObject descriptions() throws IOException {
		return builtInFile("descriptions");
	}

	private static JsonObject builtInFile(String name) throws IOException {
		try (InputStream stream = ConfigSchema.class.getResourceAsStream(ConfigLoader.DEFAULTS + name + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** The schema of a file of one number per id. */
	private static void writeNumbers(Path dir, String file, double min, double max, String description) throws IOException {
		JsonObject numbers = type("object");
		numbers.add("properties", new JsonObject());
		numbers.getAsJsonObject("properties").add("$schema", type("string"));
		JsonObject number = type("number");
		number.addProperty("minimum", min);
		number.addProperty("maximum", max);
		number.addProperty("description", description);
		numbers.add("additionalProperties", number);
		numbers.add("default", builtInFile(file));
		ConfigLoader.write(dir.resolve(file + ".schema.json"), numbers);
	}
}
