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
import obujekuto.primordial.core.config.PrimordialConfig.Preset;
import obujekuto.primordial.core.config.PrimordialConfig.Systems;
import obujekuto.primordial.hud.ZoneNames;

/**
 * Writes a JSON Schema per config file, built from the config records, their {@link Range}s and the
 * setting names exported from modifiers.xlsx. Editors use them for descriptions, ranges and autocomplete.
 */
public final class ConfigSchema {
	private ConfigSchema() {
	}

	public static void write(Path dir) throws IOException {
		Files.createDirectories(dir);
		JsonObject descriptions = descriptions();
		for (var section : ConfigLoader.SECTIONS.entrySet()) {
			String file = section.getKey();
			JsonObject fileDescriptions = descriptions.has(file) ? descriptions.getAsJsonObject(file) : new JsonObject();
			ConfigLoader.write(dir.resolve(file + ".schema.json"), section(file, section.getValue(), fileDescriptions));
		}
		ConfigLoader.write(dir.resolve(ConfigLoader.MAIN_FILE + ".schema.json"), main());
		JsonObject zoneWords = builtInFile(ConfigLoader.ZONE_NAMES);
		JsonObject zoneNames = new JsonObject();
		zoneNames.add("$schema", type("string"));
		for (String category : ZoneNames.CATEGORIES) {
			JsonObject list = type("array");
			list.add("items", type("string"));
			list.addProperty("minItems", 1);
			list.addProperty("description", "Words before " + category + " zone names, easiest first. The zone's level picks one.");
			list.add("default", zoneWords.get(category));
			zoneNames.add(category, list);
		}
		ConfigLoader.write(dir.resolve(ConfigLoader.ZONE_NAMES + ".schema.json"), root(zoneNames));
		JsonObject insulation = type("object");
		insulation.add("properties", new JsonObject());
		insulation.getAsJsonObject("properties").add("$schema", type("string"));
		JsonObject points = type("integer");
		points.addProperty("minimum", 0);
		points.addProperty("description", "Insulation points of this item when worn");
		insulation.add("additionalProperties", points);
		JsonObject insulationDefaults = builtInFile(ConfigLoader.INSULATION);
		insulationDefaults.remove("$schema");
		insulation.add("default", insulationDefaults);
		ConfigLoader.write(dir.resolve(ConfigLoader.INSULATION + ".schema.json"), insulation);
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
		ConfigLoader.write(dir.resolve(ConfigLoader.ITEM_MODIFIERS + ".schema.json"), ModifierPoolLoader.schema(ConfigLoader.ITEM_MODIFIERS, "items"));
		ConfigLoader.write(dir.resolve(ConfigLoader.MOB_MODIFIERS + ".schema.json"), ModifierPoolLoader.schema(ConfigLoader.MOB_MODIFIERS, "mobs"));
	}

	static JsonObject section(String file, Class<? extends Record> type, JsonObject descriptions) throws IOException {
		JsonObject standard = ConfigLoader.builtIn(Preset.STANDARD, file);
		JsonObject[] layers = new JsonObject[Preset.values().length];
		for (Preset preset : Preset.values()) {
			layers[preset.ordinal()] = ConfigLoader.builtIn(preset, file);
		}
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
			property.add("default", standard.get(key));
			// Each preset's value, for the config editor
			JsonObject presets = new JsonObject();
			for (Preset preset : Preset.values()) {
				presets.add(preset.id(), layers[preset.ordinal()].has(key) ? layers[preset.ordinal()].get(key) : standard.get(key));
			}
			property.add("x-presets", presets);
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
		JsonObject preset = type("string");
		JsonArray presets = new JsonArray();
		for (Preset value : Preset.values()) {
			presets.add(value.id());
		}
		preset.add("enum", presets);
		preset.addProperty("default", Preset.STANDARD.id());
		properties.add("preset", preset);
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
}
