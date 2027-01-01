package obujekuto.primordial.advancement;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.brewing.Dose;
import obujekuto.primordial.brewing.PotionItems;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.rarity.Rarity;
import obujekuto.primordial.season.Season;
import obujekuto.primordial.item.ItemModifiers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.entity.animal.wolf.Wolf;
import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.temperature.BodyTemperature;
import obujekuto.primordial.temperature.TemperatureState;
import obujekuto.primordial.temperature.WetnessState;

/**
 * Grants the Primordial advancements that no vanilla trigger covers (coredoc section 19). The advancement files
 * come from tools/generate_advancements.py.
 */
public final class Advancements {
	/** Per player, while online: the last body state, and whether they've been extreme or Soaked since. */
	private static final Map<UUID, TemperatureState> LAST_STATE = new HashMap<>();
	private static final Set<UUID> WAS_EXTREME = new HashSet<>();
	private static final Set<UUID> WAS_SOAKED = new HashSet<>();
	private static final Set<ItemStack> SEEN_BROKEN = Collections.newSetFromMap(new WeakHashMap<>());
	private static Season lastSeason;

	private Advancements() {
	}

	public static void register() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.player));
		// a new body is dry and comfortable, which isn't warming up or drying off
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				forget(newPlayer);
			}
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
				if (PrimordialConfig.get().systems().temperature() && player.gameMode().isSurvival()) {
					temperature(player);
				}
				wolves(player);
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

	/** Good as New: a Broken item went in and a working one came out of an anvil or crafting grid. */
	public static void repaired(Player player, Iterable<ItemStack> inputs, ItemStack taken) {
		boolean wasBroken = false;
		for (ItemStack input : inputs) {
			wasBroken |= input.is(taken.getItem()) && ItemData.get(input).map(ItemData::broken).orElse(false);
		}
		if (wasBroken && !ItemData.get(taken).map(ItemData::broken).orElse(false) && player instanceof ServerPlayer serverPlayer) {
			grant(serverPlayer, "survival/repaired");
		}
	}

	/** A bottle came out of a brewing stand. */
	public static void brewed(ServerPlayer player, ItemStack bottle) {
		if (PotionItems.isStrange(bottle)) {
			grant(player, "brewing/strange");
			return;
		}
		List<Dose> doses = PotionItems.doses(bottle);
		if (!doses.isEmpty() || PotionItems.isSilence(bottle)) {
			grant(player, "brewing/first");
		}
		if (doses.stream().anyMatch(dose -> dose.step() == 3)) {
			grant(player, "brewing/longest");
		}
		if (doses.stream().anyMatch(dose -> dose.rank() == 3)) {
			grant(player, "brewing/rank_three");
		}
		if (doses.size() >= 2) {
			grant(player, "brewing/mix");
		}
		if (doses.size() >= 3) {
			grant(player, "brewing/mix_three");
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

	private static void forget(ServerPlayer player) {
		LAST_STATE.remove(player.getUUID());
		WAS_EXTREME.remove(player.getUUID());
		WAS_SOAKED.remove(player.getUUID());
	}

	private static void temperature(ServerPlayer player) {
		var config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		TemperatureState state = TemperatureState.of(data.temperature(), config);
		TemperatureState last = LAST_STATE.put(player.getUUID(), state);
		boolean cold = state.compareTo(TemperatureState.COLD) <= 0;
		boolean extreme = cold || state.hot();
		if (cold) {
			grant(player, "survival/chilly");
		}
		if (state.hot()) {
			grant(player, "survival/warm");
		}
		if (data.temperature() >= config.heatStrokeAt() && BodyTemperature.affects(player)) {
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
		if (insulation >= 40) {
			grant(player, "survival/dressed_warm");
		}
		if (insulation >= 70) {
			grant(player, "survival/best_dressed");
		}
	}

	/** Good Dog and Alpha: a wolf of the player's near them wears enchanted, or Epic, armor. */
	private static void wolves(ServerPlayer player) {
		for (Wolf wolf : player.level().getEntitiesOfClass(Wolf.class, player.getBoundingBox().inflate(32), wolf -> wolf.isOwnedBy(player))) {
			ItemStack armor = wolf.getBodyArmorItem();
			if (armor.isEnchanted()) {
				grant(player, "frontier/wolf_armor");
			}
			if (ItemData.get(armor).map(data -> data.rarity().compareTo(Rarity.EPIC) >= 0).orElse(false)) {
				grant(player, "frontier/wolf_epic");
			}
		}
	}

	/** Treasure found, Broken and repaired items. */
	private static void inventory(ServerPlayer player) {
		var enchanting = PrimordialConfig.get().enchanting();
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.getEnchantments().entrySet().stream().anyMatch(entry -> entry.getIntValue() >= enchanting.maxRank())
					|| stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet().stream().anyMatch(entry -> entry.getIntValue() >= enchanting.maxRank())) {
				grant(player, "treasure/rank_x");
			}
			if (ItemModifiers.enchantmentCount(stack) >= enchanting.maxEnchantments()) {
				grant(player, "treasure/full");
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
			if (data.rarity().compareTo(Rarity.EPIC) >= 0) {
				grant(player, "treasure/epic");
			}
			if (data.rarity() == Rarity.LEGENDARY) {
				grant(player, "treasure/legendary");
			}
		}
		boolean epicSet = true;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			epicSet &= ItemData.get(player.getItemBySlot(slot)).map(data -> data.rarity().compareTo(Rarity.EPIC) >= 0).orElse(false);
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
		if (data.rarity().compareTo(Rarity.EPIC) >= 0) {
			grant(player, "frontier/epic_mob");
		}
		if (data.rarity() == Rarity.LEGENDARY) {
			grant(player, "frontier/legendary_mob");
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
}
