package obujekuto.primordial.core.config;

import obujekuto.primordial.item.ArmorStats;
import obujekuto.primordial.world.WorldConfig;

import java.util.List;
import java.util.Map;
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

/** One loaded, validated set of config values. Replaced as a whole on reload. */
public record PrimordialConfig(
		Preset preset,
		Systems systems,
		PlayerConfig player,
		LevelsConfig levels,
		RarityConfig rarity,
		TemperatureConfig temperature,
		SeasonsConfig seasons,
		LootConfig loot,
		EnchantingConfig enchanting,
		HudConfig hud,
		WorldConfig world,
		Map<String, ModifierDefinition> itemModifiers,
		Map<String, ModifierDefinition> mobModifiers,
		ZoneNames zoneNames,
		Map<String, Integer> insulation,
		Map<String, ArmorStats.Stats> armor,
		List<ConfigLoader.Override> overrides,
		List<String> warnings) {

	private static volatile PrimordialConfig current;

	public static PrimordialConfig get() {
		return current;
	}

	static void set(PrimordialConfig config) {
		current = config;
	}

	public enum Preset {
		CASUAL, STANDARD, HARDCORE;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** Which systems are on. Set in primordial.json. */
	public record Systems(boolean levels, boolean temperature, boolean seasons, boolean loot) {
	}
}
