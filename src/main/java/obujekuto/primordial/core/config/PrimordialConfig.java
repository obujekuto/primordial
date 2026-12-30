package obujekuto.primordial.core.config;

import obujekuto.primordial.item.GearStats;
import obujekuto.primordial.world.WorldConfig;

import java.util.List;
import java.util.Map;
import obujekuto.primordial.enchanting.EnchantingConfig;
import obujekuto.primordial.hud.HudConfig;
import obujekuto.primordial.mob.CombatConfig;
import obujekuto.primordial.mob.DangerConfig;
import obujekuto.primordial.loot.LootConfig;
import obujekuto.primordial.player.PlayerConfig;
import obujekuto.primordial.rarity.MobModifier;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.rarity.RarityConfig;
import obujekuto.primordial.season.SeasonsConfig;
import obujekuto.primordial.temperature.TemperatureConfig;

/** One loaded, validated set of config values. Replaced as a whole on reload. */
public record PrimordialConfig(
		Systems systems,
		PlayerConfig player,
		DangerConfig danger,
		CombatConfig combat,
		RarityConfig rarity,
		TemperatureConfig temperature,
		SeasonsConfig seasons,
		LootConfig loot,
		EnchantingConfig enchanting,
		HudConfig hud,
		WorldConfig world,
		obujekuto.primordial.quest.QuestConfig quests,
		obujekuto.primordial.patrol.PatrolsConfig patrols,
		obujekuto.primordial.brewing.BrewingConfig brewing,
		Map<String, ModifierDefinition> itemModifiers,
		Map<String, MobModifier> mobModifiers,
		Map<String, ModifierDefinition> vanillaEnchants,
		Map<String, Integer> insulation,
		Map<String, Double> biomes,
		Map<String, Double> chestDanger,
		Map<String, Double> enchantability,
		Map<String, GearStats.Stats> armor,
		Map<String, obujekuto.primordial.quest.QuestTask> questPool,
		Map<String, obujekuto.primordial.food.FoodValues> food,
		Map<String, obujekuto.primordial.temperature.HeatSource> heatSources,
		Map<String, obujekuto.primordial.patrol.PatrolMember> patrolMembers,
		Map<String, obujekuto.primordial.mob.DamageTarget> damageTargets,
		Map<String, obujekuto.primordial.brewing.PotionValues> potions,
		List<ConfigLoader.Override> overrides,
		List<String> warnings) {

	private static volatile PrimordialConfig current;

	public static PrimordialConfig get() {
		return current;
	}

	static void set(PrimordialConfig config) {
		current = config;
	}

	/** Which systems are on. Set in primordial.json. */
	public record Systems(boolean danger, boolean temperature, boolean seasons, boolean loot) {
	}
}
