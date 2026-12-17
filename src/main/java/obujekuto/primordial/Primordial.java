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
import obujekuto.primordial.item.VanillaRanks;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.item.GearStats;
import obujekuto.primordial.loot.DiamondNuggets;
import obujekuto.primordial.loot.NuggetEconomy;
import obujekuto.primordial.player.Travel;
import obujekuto.primordial.world.WorldTweaks;
import obujekuto.primordial.loot.LootDrops;
import obujekuto.primordial.mob.MobBehaviours;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.level.zone.Zones;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.advancement.Advancements;
import obujekuto.primordial.pet.PetLevels;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.SeasonalSnow;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.hud.ZoneHud;
import obujekuto.primordial.item.Elements;
import obujekuto.primordial.player.PlayerLevels;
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
		MobLevels.register();
		MobModifiers.register();
		MobBehaviours.register();
		obujekuto.primordial.mob.MobAbilities.register();
		obujekuto.primordial.mob.Stun.register();
		LootDrops.register();
		DiamondNuggets.register(); // loot changes before KillRules, which counts the kill toward area fatigue after the drops
		NuggetEconomy.register();
		Travel.register();
		WorldTweaks.register();
		GearStats.register();
		KillRules.register();
		PetLevels.register();
		Advancements.register();
		Zones.register();
		obujekuto.primordial.player.Tips.register();
		Sidebar.register();
		BodyTemperature.register(); // first sidebar lines
		Seasons.register();
		SeasonalBiomes.register();
		SeasonalSnow.register();
		ZoneHud.register();
		PlayerLevels.register();
		obujekuto.primordial.player.Ironman.register();
		ItemEffects.register();
		Elements.register();
		ItemModifiers.register();
		VanillaRanks.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> PrimordialCommand.register(dispatcher));
	}

	public static Path configDir() {
		return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
