package obujekuto.primordial.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import obujekuto.primordial.rarity.MobModifier;
import obujekuto.primordial.rarity.ModifierDefinition;

/**
 * Loads a modifier pool file (item_modifiers.json, mob_modifiers.json, vanilla_enchants.json): the built-in rows exported from
 * modifiers.xlsx, then the server's file, which may change any field of an existing modifier. A bad field is
 * skipped with a warning. {@code rollsOnField} names the list of item types or mobs a modifier rolls on.
 */
final class ModifierPoolLoader {

	private ModifierPoolLoader() {
	}

	static Map<String, ModifierDefinition> items(Path dir, String file, List<String> warnings) throws IOException {
		Map<String, ModifierDefinition> modifiers = new LinkedHashMap<>();
		for (var entry : rows(dir, file, "items", warnings).entrySet()) {
			JsonObject row = entry.getValue().getAsJsonObject();
			modifiers.put(entry.getKey(), new ModifierDefinition(entry.getKey(), row.get("name").getAsString(), row.get("description").getAsString(),
					row.get("min").getAsDouble(), row.get("max").getAsDouble(), row.get("unit").getAsString(), row.get("weight").getAsInt(),
					row.get("enabled").getAsBoolean(), strings(row, "items")));
		}
		return modifiers;
	}

	static Map<String, MobModifier> mobs(Path dir, String file, List<String> warnings) throws IOException {
		Map<String, MobModifier> modifiers = new LinkedHashMap<>();
		for (var entry : rows(dir, file, "mobs", warnings).entrySet()) {
			JsonObject row = entry.getValue().getAsJsonObject();
			modifiers.put(entry.getKey(), new MobModifier(entry.getKey(), row.get("name").getAsString(), row.get("description").getAsString(),
					row.get("value").getAsDouble(), row.get("unit").getAsString(), row.get("weight").getAsInt(),
					row.get("enabled").getAsBoolean(), strings(row, "mobs"), row.get("from_danger").getAsDouble()));
		}
		return modifiers;
	}

	private static List<String> strings(JsonObject row, String field) {
		return row.getAsJsonArray(field).asList().stream().map(JsonElement::getAsString).toList();
	}

	/** The built-in rows with the server file's changes. */
	private static JsonObject rows(Path dir, String file, String rollsOnField, List<String> warnings) throws IOException {
		JsonObject pool = builtIn(file);
		List<String> rollsOn = rollsOn(pool, rollsOnField);
		JsonObject server = ConfigLoader.readServerFile(dir, file, warnings);
		if (server == null) {
			server = new JsonObject();
			server.addProperty("$schema", ConfigLoader.schemaPath(file));
			ConfigLoader.write(dir.resolve(file + ".json"), server);
		}
		for (var entry : server.entrySet()) {
			String id = entry.getKey();
			if (id.equals("$schema")) {
				continue;
			}
			if (!pool.has(id)) {
				warnings.add(file + ".json: unknown modifier '" + id + "', ignored");
				continue;
			}
			if (!entry.getValue().isJsonObject()) {
				warnings.add(file + ".json: '" + id + "' must be an object, ignored");
				continue;
			}
			JsonObject merged = pool.getAsJsonObject(id).deepCopy();
			for (var field : entry.getValue().getAsJsonObject().entrySet()) {
				String problem = merged.has(field.getKey()) ? check(field.getKey(), field.getValue(), rollsOnField, rollsOn)
						: "is not a modifier field (" + String.join(", ", merged.keySet()) + ")";
				if (problem != null) {
					warnings.add(file + ".json: '" + id + "." + field.getKey() + "' " + problem + "; " + (merged.has(field.getKey()) ? "using " + merged.get(field.getKey()) : "ignored"));
				} else {
					merged.add(field.getKey(), field.getValue());
				}
			}
			pool.add(id, merged);
		}
		return pool;
	}

	/** Returns why the field's value can't be used, or null when it's fine. */
	private static String check(String field, JsonElement value, String rollsOnField, List<String> rollsOn) {
		boolean primitive = value.isJsonPrimitive();
		if (field.equals(rollsOnField)) {
			if (!value.isJsonArray()) {
				return "must be a list";
			}
			for (JsonElement item : value.getAsJsonArray()) {
				if (!item.isJsonPrimitive() || !rollsOn.contains(item.getAsString())) {
					return "may only contain " + String.join(", ", rollsOn);
				}
			}
			return null;
		}
		return switch (field) {
			case "name", "description", "unit" -> primitive && value.getAsJsonPrimitive().isString() ? null : "must be text";
			case "min", "max", "value" -> primitive && value.getAsJsonPrimitive().isNumber() ? null : "must be a number";
			case "weight" -> primitive && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() >= 0
					&& value.getAsDouble() == Math.rint(value.getAsDouble()) ? null : "must be a whole number from 0 up";
			case "enabled" -> primitive && value.getAsJsonPrimitive().isBoolean() ? null : "must be true or false";
			// from_danger
			default -> primitive && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() >= 0
					&& value.getAsDouble() <= 1 ? null : "must be a number from 0 to 1";
		};
	}

	private static JsonObject builtIn(String file) throws IOException {
		try (InputStream stream = ModifierPoolLoader.class.getResourceAsStream(ConfigLoader.DEFAULTS + file + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** Every item type or mob the built-in rows mention: the values a server file may use. */
	private static List<String> rollsOn(JsonObject pool, String rollsOnField) {
		Set<String> names = new LinkedHashSet<>();
		pool.entrySet().forEach(e -> e.getValue().getAsJsonObject().getAsJsonArray(rollsOnField).forEach(n -> names.add(n.getAsString())));
		return List.copyOf(names);
	}

	/** JSON Schema of a pool file: every built-in modifier id with its fields. */
	static JsonObject schema(String file, String rollsOnField) throws IOException {
		JsonObject pool = builtIn(file);
		JsonArray names = new JsonArray();
		rollsOn(pool, rollsOnField).forEach(names::add);
		JsonObject items = ConfigSchema.type("array");
		JsonObject item = ConfigSchema.type("string");
		item.add("enum", names);
		items.add("items", item);
		JsonObject weight = ConfigSchema.type("integer");
		weight.addProperty("minimum", 0);
		boolean mobs = rollsOnField.equals("mobs");
		JsonObject fields = new JsonObject();
		fields.add("name", ConfigSchema.type("string"));
		fields.add("description", ConfigSchema.type("string"));
		for (String number : mobs ? List.of("value") : List.of("min", "max")) {
			fields.add(number, ConfigSchema.type("number"));
		}
		fields.add("unit", ConfigSchema.type("string"));
		fields.add("weight", weight);
		fields.add("enabled", ConfigSchema.type("boolean"));
		if (mobs) {
			JsonObject fromDanger = ConfigSchema.type("number");
			fromDanger.addProperty("minimum", 0);
			fromDanger.addProperty("maximum", 1);
			fields.add("from_danger", fromDanger);
		}
		fields.add(rollsOnField, items);

		JsonObject properties = new JsonObject();
		properties.add("$schema", ConfigSchema.type("string"));
		for (var entry : pool.entrySet()) {
			JsonObject modifier = ConfigSchema.object(fields.deepCopy());
			JsonObject row = entry.getValue().getAsJsonObject();
			modifier.addProperty("description", row.get("name").getAsString() + ": " + (mobs ? row.get("value") : row.get("min") + "–" + row.get("max")) + " " + row.get("unit").getAsString());
			modifier.add("default", row);
			properties.add(entry.getKey(), modifier);
		}
		return ConfigSchema.root(properties);
	}
}
