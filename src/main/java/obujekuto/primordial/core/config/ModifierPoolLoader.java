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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import obujekuto.primordial.rarity.ModifierDefinition;

/**
 * Loads a modifier pool file such as item_modifiers.json: the built-in rows exported from modifiers.xlsx, then the
 * server's file, which may change any field of an existing modifier. A bad field is skipped with a warning.
 */
final class ModifierPoolLoader {
	private static final List<String> FIELDS = List.of("name", "min", "max", "unit", "weight", "enabled", "items");

	private ModifierPoolLoader() {
	}

	static Map<String, ModifierDefinition> load(Path dir, String file, List<String> rollsOn, List<String> warnings) throws IOException {
		JsonObject pool;
		try (InputStream stream = ModifierPoolLoader.class.getResourceAsStream(ConfigLoader.DEFAULTS + file + ".json")) {
			pool = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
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
				String problem = check(field.getKey(), field.getValue(), rollsOn);
				if (problem != null) {
					warnings.add(file + ".json: '" + id + "." + field.getKey() + "' " + problem + "; using " + merged.get(field.getKey()));
				} else {
					merged.add(field.getKey(), field.getValue());
				}
			}
			if (merged.get("min").getAsDouble() > merged.get("max").getAsDouble()) {
				warnings.add(file + ".json: '" + id + "' has min above max; using the built-in values");
				continue;
			}
			pool.add(id, merged);
		}

		Map<String, ModifierDefinition> modifiers = new LinkedHashMap<>();
		for (var entry : pool.entrySet()) {
			JsonObject row = entry.getValue().getAsJsonObject();
			List<String> items = new ArrayList<>();
			row.getAsJsonArray("items").forEach(item -> items.add(item.getAsString()));
			modifiers.put(entry.getKey(), new ModifierDefinition(entry.getKey(), row.get("name").getAsString(),
					row.get("min").getAsDouble(), row.get("max").getAsDouble(), row.get("unit").getAsString(),
					row.get("weight").getAsInt(), row.get("enabled").getAsBoolean(), List.copyOf(items)));
		}
		return modifiers;
	}

	/** Returns why the field's value can't be used, or null when it's fine. */
	private static String check(String field, JsonElement value, List<String> rollsOn) {
		boolean primitive = value.isJsonPrimitive();
		return switch (field) {
			case "name", "unit" -> primitive && value.getAsJsonPrimitive().isString() ? null : "must be text";
			case "min", "max" -> primitive && value.getAsJsonPrimitive().isNumber() ? null : "must be a number";
			case "weight" -> primitive && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() >= 0
					&& value.getAsDouble() == Math.rint(value.getAsDouble()) ? null : "must be a whole number from 0 up";
			case "enabled" -> primitive && value.getAsJsonPrimitive().isBoolean() ? null : "must be true or false";
			case "items" -> {
				if (!value.isJsonArray()) {
					yield "must be a list";
				}
				for (JsonElement item : value.getAsJsonArray()) {
					if (!item.isJsonPrimitive() || !rollsOn.contains(item.getAsString())) {
						yield "may only contain " + String.join(", ", rollsOn);
					}
				}
				yield null;
			}
			default -> "is not a modifier field (" + String.join(", ", FIELDS) + ")";
		};
	}

	/** JSON Schema of a pool file: every built-in modifier id with its fields. */
	static JsonObject schema(String file, List<String> rollsOn) throws IOException {
		JsonObject pool;
		try (InputStream stream = ModifierPoolLoader.class.getResourceAsStream(ConfigLoader.DEFAULTS + file + ".json")) {
			pool = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
		JsonArray names = new JsonArray();
		rollsOn.forEach(names::add);
		JsonObject items = ConfigSchema.type("array");
		JsonObject item = ConfigSchema.type("string");
		item.add("enum", names);
		items.add("items", item);
		JsonObject weight = ConfigSchema.type("integer");
		weight.addProperty("minimum", 0);
		JsonObject fields = new JsonObject();
		fields.add("name", ConfigSchema.type("string"));
		fields.add("min", ConfigSchema.type("number"));
		fields.add("max", ConfigSchema.type("number"));
		fields.add("unit", ConfigSchema.type("string"));
		fields.add("weight", weight);
		fields.add("enabled", ConfigSchema.type("boolean"));
		fields.add("items", items);

		JsonObject properties = new JsonObject();
		properties.add("$schema", ConfigSchema.type("string"));
		for (var entry : pool.entrySet()) {
			JsonObject modifier = ConfigSchema.object(fields.deepCopy());
			JsonObject row = entry.getValue().getAsJsonObject();
			modifier.addProperty("description", row.get("name").getAsString() + ": " + row.get("min") + "–" + row.get("max") + " " + row.get("unit").getAsString());
			modifier.add("default", row);
			properties.add(entry.getKey(), modifier);
		}
		return ConfigSchema.root(properties);
	}
}
