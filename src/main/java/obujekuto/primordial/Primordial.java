package obujekuto.primordial;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import obujekuto.primordial.core.command.PrimordialCommand;
import obujekuto.primordial.core.config.ConfigLoader;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.item.ItemModifiers;
import obujekuto.primordial.item.Surefooted;
import obujekuto.primordial.item.VanillaRanks;
import obujekuto.primordial.mob.Legendary;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.loot.DiamondNuggets;
import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.player.Travel;
import obujekuto.primordial.world.WorldTweaks;
import obujekuto.primordial.loot.LootDrops;
import obujekuto.primordial.mob.MobBehaviours;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.SeasonalSnow;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.item.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Primordial implements ModInitializer {
	public static final String MOD_ID = "primordial";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		try {
			ConfigLoader.load(configDir()).warnings().forEach(LOGGER::warn);
		} catch (IOException e) {
			throw new UncheckedIOException("Can't load config from " + configDir(), e);
		}
		PrimordialData.register();
		MobRarity.register();
		Legendary.register();
		MobModifiers.register();
		MobBehaviours.register();
		obujekuto.primordial.mob.MobAbilities.register();
		obujekuto.primordial.mob.MobAttacks.register();
		obujekuto.primordial.mob.Stun.register();
		LootDrops.register();
		DiamondNuggets.register(); // loot changes before KillRules, which counts the kill toward area fatigue after the drops
		NuggetEconomy.register();
		Travel.register();
		WorldTweaks.register();
		obujekuto.primordial.terrain.BetaTerrain.register();
		KillRules.register();
		Advancements.register();
		Sidebar.register(); // its Danger line first
		BodyTemperature.register(); // the next sidebar lines
		Seasons.register();
		SeasonalBiomes.register();
		SeasonalSnow.register();
		obujekuto.primordial.player.Ironman.register();
		ItemEffects.register();
		Surefooted.register();
		obujekuto.primordial.item.BrokenItems.register();
		obujekuto.primordial.item.ToolEffects.register();
		Elements.register();
		ItemModifiers.register();
		VanillaRanks.register();
		obujekuto.primordial.quest.Quests.register();
		obujekuto.primordial.patrol.Patrols.register();
		obujekuto.primordial.brewing.EffectStrengths.register();
		obujekuto.primordial.brewing.PotionItems.register();
		obujekuto.primordial.brewing.LuckRolls.register(); // last of the loot changes
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> PrimordialCommand.register(dispatcher));
	}

	public static Path configDir() {
		return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
