package obujekuto.primordial.core.config;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import obujekuto.primordial.Primordial;

/**
 * Checks at server start that every enchantment and modifier id the code reads exists: a misspelled id would
 * otherwise silently do nothing. Logs a warning per missing id.
 */
public final class ReferenceCheck {
	/** Item modifiers read in code by id; each needs a config entry and a primordial: enchantment. */
	private static final Set<String> ITEM_IDS = Set.of("bountiful", "crippling", "executing", "felling", "fire_protection", "frost_protection", "frostbitten", "harvesting", "hearty",
			"insulated", "keen", "magnetic", "marking", "nightsight", "nimble", "parrying", "permeable", "poison_protection", "prospecting",
			"rallying", "reaping", "reeling", "reflective", "resilient", "savage", "sifting", "smelting", "spiked", "stunning", "sturdy", "tilling",
			"vampiric", "veining", "velocity", "venomous", "water_repellent", "weakening", "wither_protection", "withering",
			"aerial", "avenging", "barbed", "buoyant", "disarming", "discerning", "enriching", "excavating", "foraging", "grappling", "marching", "invigorating", "pruning",
			"ready", "repelling", "resonant", "shepherding", "sowing", "trailblazing", "tunneling", "unearthing", "verdant", "wide",
			"beheading", "gathering", "melee_protection", "surefooted", "swift_strike");
	/** Mob modifiers read in code by id; each needs a config entry. */
	private static final Set<String> MOB_IDS = Set.of("armored", "arrowproof", "berserking", "blinding", "blinking", "bombardier", "booming", "brewing", "brutal", "charged", "devouring", "draconic", "elusive",
			"enraging", "ethereal", "executing", "famishing", "fanged", "fatiguing", "fiery", "fireproof", "frostbitten", "frostproof", "grievous", "gusting", "hailing", "hardened", "hasted", "healer", "hindering", "homing", "hooking", "howling", "hulking", "illusory", "infested", "launching", "leaping", "marking",
			"oozing", "poisonproof", "precise", "rallying", "ramming", "rapid", "regenerating", "scorching", "sharpshooter", "shieldbreaking", "shielded", "shrouded", "slamming", "stormcaller", "stunning", "summoner",
			"sundering", "sunproof", "thorned", "unstoppable", "venomous", "vexing", "volatile", "volley", "warding", "weakening", "weaving", "wind_charged", "withering", "witherproof");

	private ReferenceCheck() {
	}

	public static void register(List<String> codeEnchantments) {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> missing(server, codeEnchantments).forEach(Primordial.LOGGER::warn));
	}

	static List<String> missing(MinecraftServer server, List<String> codeEnchantments) {
		var config = PrimordialConfig.get();
		var enchantments = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		Stream<String> configured = config.itemModifiers().keySet().stream()
				.filter(id -> !enchantments.containsKey(Primordial.id(id)))
				.map(id -> "item_modifiers.json: '" + id + "' has no enchantment primordial:" + id);
		Stream<String> items = ITEM_IDS.stream().filter(id -> !config.itemModifiers().containsKey(id))
				.map(id -> "Item modifier '" + id + "' is used in code but missing from item_modifiers.json");
		Stream<String> mobs = MOB_IDS.stream().filter(id -> !config.mobModifiers().containsKey(id))
				.map(id -> "Mob modifier '" + id + "' is used in code but missing from mob_modifiers.json");
		Stream<String> code = codeEnchantments.stream().filter(id -> !enchantments.containsKey(Identifier.parse(id)))
				.map(id -> "Enchantment " + id + " is used in code but doesn't exist");
		return Stream.of(configured, items, mobs, code).flatMap(s -> s).sorted().toList();
	}
}
