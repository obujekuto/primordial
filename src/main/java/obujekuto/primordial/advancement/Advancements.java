package obujekuto.primordial.advancement;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelDifference;
import obujekuto.primordial.level.zone.Zones;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.loot.Shard;
import obujekuto.primordial.loot.ShardItems;
import obujekuto.primordial.rarity.Rarity;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.temperature.TemperatureState;
import obujekuto.primordial.temperature.WetnessState;

/**
 * Grants the Primordial advancements that no vanilla trigger covers (coredoc section 19), and sends each
 * advancement's tip in chat when it is earned. The advancement files come from tools/generate_advancements.py.
 */
public final class Advancements {
	private static final Map<String, String> TIPS = new HashMap<>();
	/** Per player, while online: the last body state, and whether they've been extreme or Soaked since. */
	private static final Map<UUID, TemperatureState> LAST_STATE = new HashMap<>();
	private static final Set<UUID> WAS_EXTREME = new HashSet<>();
	private static final Set<UUID> WAS_SOAKED = new HashSet<>();
	private static final Set<ItemStack> SEEN_BROKEN = Collections.newSetFromMap(new WeakHashMap<>());
	private static Season lastSeason;

	private Advancements() {
	}

	public static void register() {
		try (InputStream stream = Advancements.class.getResourceAsStream("/data/primordial/advancement_tips.json")) {
			JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()
					.entrySet().forEach(entry -> TIPS.put(entry.getKey(), entry.getValue().getAsString()));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LAST_STATE.remove(handler.player.getUUID());
			WAS_EXTREME.remove(handler.player.getUUID());
			WAS_SOAKED.remove(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			LAST_STATE.clear();
			WAS_EXTREME.clear();
			WAS_SOAKED.clear();
			lastSeason = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			Season season = Seasons.current(server.overworld());
			boolean seasonChanged = lastSeason != null && season != lastSeason;
			lastSeason = season;
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (season != null) {
					if (seasonChanged) {
						grant(player, "survival/season_change");
					}
					if (season == Season.WINTER) {
						grant(player, "survival/first_winter");
					}
					grant(player, "survival/full_year", season.name().toLowerCase(Locale.ROOT));
				}
				if (PrimordialConfig.get().systems().temperature()) {
					temperature(player);
				}
				progress(player);
				inventory(player);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && victim instanceof Mob mob) {
				killed(player, mob);
			}
		});
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
					&& Seasons.current(level) == Season.WINTER) {
				grant(serverPlayer, "survival/greenhouse");
			}
		});
	}

	/** Good as New: a Broken item went in and a working one came out of an anvil, grindstone or crafting grid. */
	public static void repaired(Player player, Iterable<ItemStack> inputs, ItemStack taken) {
		boolean wasBroken = false;
		for (ItemStack input : inputs) {
			wasBroken |= input.is(taken.getItem()) && ItemData.get(input).map(ItemData::broken).orElse(false);
		}
		if (wasBroken && !ItemData.get(taken).map(ItemData::broken).orElse(false) && player instanceof ServerPlayer serverPlayer) {
			grant(serverPlayer, "survival/repaired");
		}
	}

	/** Awards the advancement's only criterion, and its tab's root so the tab shows. */
	public static void grant(ServerPlayer player, String path) {
		grant(player, path, "done");
	}

	public static void grant(ServerPlayer player, String path, String criterion) {
		var manager = player.level().getServer().getAdvancements();
		AdvancementHolder root = manager.get(Primordial.id(path.substring(0, path.indexOf('/')) + "/root"));
		AdvancementHolder advancement = manager.get(Primordial.id(path));
		if (root != null && !path.endsWith("/root")) {
			player.getAdvancements().award(root, "done");
		}
		if (advancement != null) {
			player.getAdvancements().award(advancement, criterion);
		}
	}

	/** The gray chat tip for a Primordial advancement the player just completed. */
	public static Optional<Component> tip(AdvancementHolder advancement) {
		if (!advancement.id().getNamespace().equals(Primordial.MOD_ID)) {
			return Optional.empty();
		}
		return Optional.ofNullable(TIPS.get(advancement.id().getPath()))
				.map(tip -> Component.literal("Tip: " + tip).withStyle(ChatFormatting.GRAY));
	}

	private static void temperature(ServerPlayer player) {
		var config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		TemperatureState state = TemperatureState.of(data.temperature(), config);
		TemperatureState last = LAST_STATE.put(player.getUUID(), state);
		boolean cold = state.compareTo(TemperatureState.CHILLY) <= 0;
		boolean extreme = state == TemperatureState.COLD || state == TemperatureState.FREEZING || state.compareTo(TemperatureState.HOT) >= 0;
		if (cold) {
			grant(player, "survival/chilly");
		}
		if (state.compareTo(TemperatureState.HOT) >= 0) {
			grant(player, "survival/warm");
		}
		if (state == TemperatureState.HEAT_STROKE) {
			grant(player, "survival/heat_stroke");
		}
		if (player.hasEffect(MobEffects.FREEZING)) {
			grant(player, "survival/frozen");
		}
		if (last != null && last.compareTo(TemperatureState.COLD) <= 0 && state.compareTo(TemperatureState.COLD) > 0
				&& BodyTemperature.heatSource(player) > 0) {
			grant(player, "survival/warm_up");
		}
		if (extreme) {
			WAS_EXTREME.add(player.getUUID());
		} else if (state == TemperatureState.COMFORTABLE && player.getY() < 40 && WAS_EXTREME.remove(player.getUUID())) {
			grant(player, "survival/cave_shelter");
		}

		WetnessState wetness = WetnessState.of(data.wetness(), config);
		if (wetness.compareTo(WetnessState.WET) >= 0) {
			grant(player, "survival/wet");
		}
		if (wetness == WetnessState.DRENCHED) {
			grant(player, "survival/drenched");
		}
		if (wetness.compareTo(WetnessState.SOAKED) >= 0) {
			WAS_SOAKED.add(player.getUUID());
		} else if (wetness == WetnessState.DRY && WAS_SOAKED.remove(player.getUUID())) {
			grant(player, "survival/dry_off");
		}
		double insulation = BodyTemperature.effectiveInsulation(player);
		if (insulation >= 0.6) {
			grant(player, "survival/dressed_warm");
		}
		if (insulation >= 0.8) {
			grant(player, "survival/best_dressed");
		}
	}

	private static void progress(ServerPlayer player) {
		int level = player.experienceLevel;
		if (level >= 10) {
			grant(player, "frontier/player_10");
		}
		if (level >= 40) {
			grant(player, "frontier/player_40");
		}
		if (level >= PrimordialConfig.get().player().maxLevel()) {
			grant(player, "frontier/player_80");
		}
		int zones = player.getAttachedOrCreate(PrimordialData.PLAYER).discoveredZones().size();
		if (zones >= 10) {
			grant(player, "frontier/explorer");
		}
		if (zones >= 50) {
			grant(player, "frontier/cartographer");
		}
		ServerLevel world = player.level();
		Zones.zoneAt(world, player.chunkPosition().x(), player.chunkPosition().z()).ifPresent(zone -> {
			if (zone.maxLevel() >= 10) {
				grant(player, "frontier/level_10");
			}
			if (zone.maxLevel() >= 40) {
				grant(player, "frontier/level_40");
			}
			if (zone.maxLevel() >= PrimordialConfig.get().player().maxLevel() && world.dimension() == Level.OVERWORLD) {
				grant(player, "frontier/level_80");
			}
		});
	}

	/** Treasure found, Broken and repaired items. */
	private static void inventory(ServerPlayer player) {
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (ShardItems.ofShard(stack).isPresent()) {
				grant(player, "treasure/shard");
			}
			Optional<ItemData> found = ItemData.get(stack);
			if (found.isEmpty()) {
				continue;
			}
			ItemData data = found.get();
			if (data.broken()) {
				grant(player, "survival/broken");
				SEEN_BROKEN.add(stack);
			} else if (SEEN_BROKEN.remove(stack)) {
				grant(player, "survival/repaired");
			}
			if (data.rarity().compareTo(Rarity.UNCOMMON) >= 0) {
				grant(player, "treasure/uncommon");
			}
			if (data.rarity().compareTo(Rarity.RARE) >= 0) {
				grant(player, "treasure/rare");
			}
			if (data.rarity() == Rarity.EPIC) {
				grant(player, "treasure/epic");
			}
			if (data.itemLevel() >= 60 && data.rarity() != Rarity.COMMON) {
				grant(player, "treasure/high_item_level");
			}
		}
		boolean epicSet = true;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			epicSet &= ItemData.get(player.getItemBySlot(slot)).map(data -> data.rarity() == Rarity.EPIC).orElse(false);
		}
		if (epicSet) {
			grant(player, "treasure/epic_set");
		}
	}

	private static void killed(ServerPlayer player, Mob mob) {
		MobData data = mob.getAttached(PrimordialData.MOB);
		if (data == null) {
			return;
		}
		if (data.rarity().compareTo(Rarity.UNCOMMON) >= 0) {
			grant(player, "frontier/uncommon_mob");
		}
		if (data.rarity().compareTo(Rarity.RARE) >= 0) {
			grant(player, "frontier/rare_mob");
		}
		if (data.rarity() == Rarity.EPIC) {
			grant(player, "frontier/epic_mob");
			if (data.level() >= PrimordialConfig.get().player().maxLevel()) {
				grant(player, "frontier/epic_80");
			}
		}
		if (LevelDifference.xpMultiplier(data.level(), player.experienceLevel, PrimordialConfig.get().levels()) == 0) {
			grant(player, "frontier/gray_mob");
		}
		if (KillRules.fatigueMultiplier(mob) <= 0.5) {
			grant(player, "frontier/fatigue");
		}
	}

	/** A player was hit by a Freezing mob. */
	public static void freezingHit(LivingEntity victim) {
		if (victim instanceof ServerPlayer player) {
			grant(player, "frontier/freezing_mob");
		}
	}

	/** A shard's roll landed on an item in the player's inventory. */
	public static void shardApplied(ServerPlayer player, Shard shard, Rarity before, Rarity after) {
		grant(player, switch (shard) {
			case TIDES -> "treasure/tides";
			case RESONANCE -> "treasure/resonance";
			case ECHOES -> "treasure/echoes";
		});
		if (after.compareTo(before) > 0) {
			grant(player, "treasure/upgrade");
		}
	}

	/** A pet owned by the player reached a new level. */
	public static void petLevel(ServerPlayer owner, int level) {
		grant(owner, "frontier/pet_level");
		if (level >= 20) {
			grant(owner, "frontier/pet_20");
		}
		if (level >= PrimordialConfig.get().player().maxLevel()) {
			grant(owner, "frontier/pet_80");
		}
	}
}
