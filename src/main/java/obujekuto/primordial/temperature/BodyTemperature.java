package obujekuto.primordial.temperature;

import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.quest.QuestTask;
import obujekuto.primordial.quest.Quests;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.Seasons;

/**
 * Every second each player's wetness rises or dries, and their body temperature (°C) moves toward the temperature
 * they feel: the environment after their insulation and wetness. The body's state slows them when Frigid or Hot,
 * makes them hungrier away from Comfortable, pulses Darkness when Hot, freezes them when Freezing and gives them heat
 * stroke when Overheating. In Creative and Spectator, for a player's
 * first minutes and shortly after each death, the values change the same way, without any of the effects.
 */
public final class BodyTemperature {
	private static final Identifier SPEED = Primordial.id("temperature_speed");
	private static final Identifier MINING = Primordial.id("temperature_mining");
	/** Endure quests count seconds the body stays Comfortable while the outside is at most this cold, or at least this hot. */
	private static final double ENDURE_COLD = -10;
	private static final double ENDURE_HOT = 32;
	/** Effects from the body's state last a little past the next second's refresh. */
	private static final int EFFECT_TICKS = 60;
	private static final Map<ServerPlayer, Integer> HEAT_STROKE_TICKS = new WeakHashMap<>();
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	/** Heat stroke damage reaches heat_stroke_max at this body temperature. */
	private static final double HEAT_STROKE_FULL_AT = 50;
	/** Pieces of the leather set: its insulation is where a Freezing hit is shortest. */
	private static final List<String> LEATHER = List.of("minecraft:leather_helmet", "minecraft:leather_chestplate", "minecraft:leather_leggings",
			"minecraft:leather_boots");
	/** heat_sources.json by block, rebuilt when the config is reloaded. Lava cauldrons warm like lava. */
	private static Map<Block, HeatSource> heatBlocks = Map.of();
	private static Map<String, HeatSource> heatBlocksFrom;

	private BodyTemperature() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!server.tickRateManager().runsNormally() || !PrimordialConfig.get().systems().temperature()) {
				return;
			}
			// each player once a second, spread over the second
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + player.getUUID().hashCode()) % 20 == 0) {
					tick(player);
				}
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) {
				respawned(newPlayer);
			}
		});
		// the body's temperature, not the outside's, colored by its state: the color changes where the effects do
		Sidebar.addLine("temperature", Component.literal("Temperature"), player -> {
			if (!PrimordialConfig.get().systems().temperature()) {
				return Optional.empty();
			}
			long body = Math.round(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature());
			return Optional.of(Component.literal(body + "°C").withColor(state(player).color()));
		});
		Sidebar.addLine("insulation", Component.literal("Insulation"), player -> PrimordialConfig.get().systems().temperature()
				? Optional.of(Component.literal(String.format("%+d°C", Math.round(effectiveInsulation(player)))))
				: Optional.empty());
		Sidebar.addLine("wetness", Component.literal("Wetness"), player -> {
			if (!PrimordialConfig.get().systems().temperature()) {
				return Optional.empty();
			}
			WetnessState wet = WetnessState.of(player.getAttachedOrCreate(PrimordialData.PLAYER).wetness(), PrimordialConfig.get().temperature());
			return Optional.of(Component.literal(wet.label()).withColor(wet.color()));
		});
	}

	public static TemperatureState state(ServerPlayer player) {
		return TemperatureState.of(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), PrimordialConfig.get().temperature());
	}

	/** After a death: a comfortable, dry body and a short protection, or what is left of a longer one. */
	public static void respawned(ServerPlayer player) {
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		player.setAttached(PrimordialData.PLAYER, data.withTemperature(PlayerData.DEFAULT.temperature()).withWetness(0)
				.withProtection(Math.max(protection(data), PrimordialConfig.get().temperature().respawnProtection() * 60)));
	}

	/** Seconds left before temperature affects the player. */
	private static int protection(PlayerData data) {
		return data.protection().orElse(PrimordialConfig.get().temperature().newPlayerProtection() * 60);
	}

	/** Whether the body's temperature does anything to the player: in Survival and Adventure, once their protection is over. */
	public static boolean affects(ServerPlayer player) {
		return player.gameMode().isSurvival() && protection(player.getAttachedOrCreate(PrimordialData.PLAYER)) <= 0;
	}

	/** One second: wetness changes, the body follows the environment, then the state's effects are applied if temperature affects the player. */
	public static void tick(ServerPlayer player) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		double heat = heatSource(player);
		double environment = environment(player, heat);
		int wetness = Math.clamp(data.wetness() + wholePoints(wetnessChange(player, heat, environment), player.getRandom().nextDouble()), 0, 100);
		WetnessState wet = WetnessState.of(wetness, config);
		double points = insulation(player);
		double insulation = points < 0 ? points : points * wet.insulationMultiplier(config);
		double feelsLike = TemperatureModel.feelsLike(environment, insulation, wet.chill(config), config);
		double body = TemperatureModel.step(data.temperature(), feelsLike, config.temperatureSpeed() * (player.isInWater() ? config.waterSpeed() : 1));
		if (body > data.temperature() && player.hasEffect(MobEffects.FREEZING)) {
			body -= (body - data.temperature()) * config.freezingSlowsWarming();
		}
		player.setAttached(PrimordialData.PLAYER, data.withTemperature(body).withWetness(wetness));

		if (!affects(player)) {
			if (player.gameMode().isSurvival()) {
				player.setAttached(PrimordialData.PLAYER, player.getAttached(PrimordialData.PLAYER).withProtection(protection(data) - 1));
			}
			slow(player, Attributes.MOVEMENT_SPEED, SPEED, 0);
			slow(player, Attributes.BLOCK_BREAK_SPEED, MINING, 0);
			HEAT_STROKE_TICKS.remove(player);
			return;
		}
		TemperatureState state = TemperatureState.of(body, config);
		slow(player, Attributes.MOVEMENT_SPEED, SPEED, state.frigid() ? config.coldSlowness() : state.hot() ? config.hotSlowness() : 0);
		slow(player, Attributes.BLOCK_BREAK_SPEED, MINING, state.frigid() ? config.coldMiningSlowness() : state.hot() ? config.hotMiningSlowness() : 0);
		// this runs every 20 ticks, so exactly one run per interval starts a pulse
		if (state == TemperatureState.HOT && config.hotDarknessSeconds() > 0 && player.tickCount % (config.hotDarknessInterval() * 20) < 20) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, config.hotDarknessSeconds() * 20));
		}
		if (state == TemperatureState.COMFORTABLE) {
			String extreme = environment <= ENDURE_COLD ? "cold" : environment >= ENDURE_HOT ? "hot" : null;
			if (extreme != null) {
				Quests.progress(player, QuestTask.Type.ENDURE, task -> task.with().equals(extreme), 1);
			}
		}
		if (state == TemperatureState.FREEZING) {
			player.addEffect(new MobEffectInstance(MobEffects.FREEZING, EFFECT_TICKS));
		}
		heatStroke(player, body, state == TemperatureState.OVERHEATING, config);
	}

	/**
	 * Hunger: the player's own exhaustion grows by hunger_drain while Cold or Warm, twice that while Frigid, Hot or worse.
	 * Called for every bit of exhaustion a player causes.
	 */
	public static float scaleExhaustion(ServerPlayer player, float exhaustion) {
		if (!PrimordialConfig.get().systems().temperature() || !affects(player)) {
			return exhaustion;
		}
		int away = switch (state(player)) {
			case COMFORTABLE -> 0;
			case COLD, WARM -> 1;
			case FREEZING, FRIGID, HOT, OVERHEATING -> 2;
		};
		return (float) (exhaustion * (1 + away * PrimordialConfig.get().temperature().hungerDrain()));
	}

	/**
	 * The saturation the client is told. Vanilla shakes the hunger bar at 0, its only use there, so it shakes while the
	 * body's temperature costs extra hunger. The player's real saturation stays as it is.
	 */
	public static float shownSaturation(ServerPlayer player, float saturation) {
		return scaleExhaustion(player, 1) > 1 ? 0 : saturation;
	}

	/**
	 * Heat stroke: Blindness at once, then after heat_stroke_delay ticks damage every heat_stroke_interval, from
	 * heat_stroke_min at heat_stroke_at growing to heat_stroke_max at 50 °C. Fire and lava hurt instead.
	 */
	private static void heatStroke(ServerPlayer player, double body, boolean active, TemperatureConfig config) {
		if (!active) {
			HEAT_STROKE_TICKS.remove(player);
			return;
		}
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, EFFECT_TICKS));
		int ticks = HEAT_STROKE_TICKS.merge(player, 20, Integer::sum);
		int past = ticks - config.heatStrokeDelay();
		if (past < 0 || past % config.heatStrokeInterval() >= 20 || player.isOnFire() || player.isInLava()) {
			return;
		}
		double heat = Math.clamp((body - config.heatStrokeAt()) / Math.max(1, HEAT_STROKE_FULL_AT - config.heatStrokeAt()), 0, 1);
		double damage = (config.heatStrokeMin() + (config.heatStrokeMax() - config.heatStrokeMin()) * heat) * config.temperatureDamage();
		player.hurtServer(player.level(), player.damageSources().dryOut(), (float) damage);
	}

	/** Freeze damage to players is scaled by temperature_damage. */
	public static float scaleColdDamage(float amount, LivingEntity victim, DamageSource source) {
		return victim instanceof ServerPlayer && source.is(DamageTypes.FREEZE)
				? (float) (amount * PrimordialConfig.get().temperature().temperatureDamage())
				: amount;
	}

	/** A Freezing hit on a player chills the body and lasts less the better they're insulated: shortest at a full leather set's insulation. */
	public static int freezingHit(LivingEntity victim, int ticks, boolean chill) {
		if (!(victim instanceof ServerPlayer player) || !PrimordialConfig.get().systems().temperature()) {
			return ticks;
		}
		TemperatureConfig config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		if (chill) {
			player.setAttached(PrimordialData.PLAYER, data.withTemperature(Math.max(-100, data.temperature() + config.freezingHitChill())));
		}
		double leather = LEATHER.stream().mapToInt(id -> PrimordialConfig.get().insulation().getOrDefault(id, 0)).sum();
		double share = leather > 0 ? Math.clamp(effectiveInsulation(player) / leather, 0, 1) : 0;
		return (int) Math.round(ticks * (1 - config.freezingInsulation() * share));
	}

	/** Insulation points after the wetness multiplier; negative points (Permeable) are a heat shield and stay as they are. */
	public static double effectiveInsulation(ServerPlayer player) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		int wetness = player.getAttachedOrCreate(PrimordialData.PLAYER).wetness();
		double points = insulation(player);
		return points < 0 ? points : points * WetnessState.of(wetness, config).insulationMultiplier(config);
	}

	/**
	 * Wetness gained this second from water, rain and powder snow, slowed by Waterproof; or, with nothing wetting
	 * the player, lost to drying, faster by a heat source or in warmth and with Waterproof.
	 */
	public static double wetnessChange(ServerPlayer player) {
		return wetnessChange(player, heatSource(player));
	}

	private static double wetnessChange(ServerPlayer player, double heatSource) {
		return wetnessChange(player, heatSource, environment(player, heatSource));
	}

	/**
	 * A wetness change as whole points: a fraction becomes a full point that share of the time, so drying by 0.08 a
	 * second still takes 1 point off every 12.5 seconds on average. {@code roll} is random, from 0 to 1.
	 */
	public static int wholePoints(double change, double roll) {
		return (int) Math.floor(change + roll);
	}

	/** {@link #wetnessChange(ServerPlayer)} with the heat source warmth and the environment already worked out. */
	private static double wetnessChange(ServerPlayer player, double heatSource, double environment) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		ServerLevel level = player.level();
		double gain = 0;
		if (player.isUnderWater()) {
			gain = config.wetSwimming();
		} else if (player.isInWater()) {
			gain = config.wetInWater();
		} else if (player.isInPowderSnow) {
			gain = config.wetPowderSnow();
		} else if (level.isRainingAt(BlockPos.containing(player.getEyePosition()))) {
			gain = config.wetRain();
		}
		double repellent = 1;
		double drying = 1;
		for (EquipmentSlot slot : WORN) {
			ItemStack stack = player.getItemBySlot(slot);
			double waterproof = ItemEffects.value(stack, "water_repellent");
			repellent *= 1 - waterproof;
			drying += waterproof;
		}
		if (gain > 0) {
			return gain * config.wetnessGain() * repellent;
		}
		double strongest = heatBlocks().values().stream().mapToDouble(HeatSource::warmth).max().orElse(0);
		return -TemperatureModel.drying(environment, heatSource, strongest, config) * drying;
	}

	/** Worn insulation points, 1 °C each; negative points are a heat shield. */
	public static double insulation(ServerPlayer player) {
		double points = 0;
		for (EquipmentSlot slot : WORN) {
			points += points(player.getItemBySlot(slot));
		}
		return points;
	}

	/** One piece's insulation points: the item's own, plus its Insulated and minus its Permeable modifier. */
	public static double points(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		return PrimordialConfig.get().insulation().getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 0)
				+ ItemEffects.value(stack, "insulated") - ItemEffects.value(stack, "permeable");
	}

	/** The temperature around the player, before what they wear (coredoc section 8). */
	public static double environment(ServerPlayer player) {
		return environment(player, heatSource(player));
	}

	private static double environment(ServerPlayer player, double heatSource) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		ServerLevel level = player.level();
		BlockPos pos = player.blockPosition();
		Holder<Biome> here = level.getBiome(pos);
		Biome biome = here.value();
		// the base biome's temperature; the season's offset is added separately
		Holder<Biome> base = SeasonalBiomes.base(here);
		float baseTemperature = base.value().getBaseTemperature();
		boolean sky = level.canSeeSky(pos);
		boolean dryHot = !biome.hasPrecipitation() && baseTemperature >= 2.0f;

		Double listed = listed(base);
		double temperature = level.dimension() == Level.END ? config.envEnd()
				: listed != null ? listed
				: level.dimension() == Level.NETHER ? config.envNether()
				: TemperatureModel.biome(baseTemperature, config);
		temperature += Seasons.temperature(level);
		if (sky && level.dimensionType().hasSkyLight() && level.isDarkOutside()) {
			temperature += dryHot ? config.envNightDesert() : config.envNight();
		}
		if (sky && level.isRaining()) {
			Biome.Precipitation precipitation = biome.getPrecipitationAt(pos, level.getSeaLevel());
			if (precipitation == Biome.Precipitation.SNOW) {
				temperature += config.envSnowfall();
			} else if (precipitation == Biome.Precipitation.RAIN) {
				temperature += level.isThundering() ? config.envThunderstorm() : config.envRain();
			}
		}
		if (pos.getY() > 100) {
			temperature += (pos.getY() - 100) / 8.0 * config.envAltitude();
		}
		if (!sky && level.dimension() == Level.OVERWORLD) {
			temperature += (config.comfortable() - temperature) * TemperatureModel.shelterPull(pos.getY(), config);
		}
		temperature = Math.max(temperature, Math.min(temperature + heatSource, config.heatSourceMaxC()));
		if (player.isInWater()) {
			temperature += config.envWater();
		}
		return temperature;
	}

	/** The biome's temperature in biomes.json, or null if it isn't there. */
	static Double listed(Holder<Biome> base) {
		return base.unwrapKey().map(key -> PrimordialConfig.get().biomes().get(key.identifier().toString())).orElse(null);
	}

	public static double heatSource(ServerPlayer player) {
		return heatSource(player.level(), player.blockPosition());
	}

	/**
	 * The warmest lit heat source nearby (heat_sources.json): each warms by its full warmth next to it, fading to
	 * nothing at its reach; environment() stops it at heat_source_max_c. Chunk sections without any heat source block
	 * are skipped whole.
	 */
	public static double heatSource(ServerLevel level, BlockPos center) {
		Map<Block, HeatSource> sources = heatBlocks();
		int range = sources.values().stream().mapToInt(HeatSource::reach).max().orElse(0);
		double warmest = 0;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = center.getX() - range, maxX = center.getX() + range;
		int minY = Math.max(level.getMinY(), center.getY() - range), maxY = Math.min(level.getMaxY(), center.getY() + range);
		int minZ = center.getZ() - range, maxZ = center.getZ() + range;
		for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
			for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
					LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
					if (section.hasOnlyAir() || !section.maybeHas(state -> sources.containsKey(state.getBlock()))) {
						continue;
					}
					for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
						for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
							for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
								BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
								HeatSource source = sources.get(state.getBlock());
								if (source != null && state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) {
									double distance = Math.sqrt(pos.set(x, y, z).distSqr(center));
									warmest = Math.max(warmest, source.warmth() * (1 - Math.max(0, distance - 1) / source.reach()));
								}
							}
						}
					}
				}
			}
		}
		return warmest;
	}

	private static Map<Block, HeatSource> heatBlocks() {
		Map<String, HeatSource> configured = PrimordialConfig.get().heatSources();
		if (configured != heatBlocksFrom) {
			Map<Block, HeatSource> blocks = new HashMap<>();
			configured.forEach((id, source) -> BuiltInRegistries.BLOCK.getOptional(Identifier.parse(id)).ifPresent(block -> blocks.put(block, source)));
			if (blocks.containsKey(Blocks.LAVA)) {
				blocks.putIfAbsent(Blocks.LAVA_CAULDRON, blocks.get(Blocks.LAVA));
			}
			heatBlocks = Map.copyOf(blocks);
			heatBlocksFrom = configured;
		}
		return heatBlocks;
	}

	private static void slow(ServerPlayer player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
			Identifier id, double share) {
		var instance = player.getAttribute(attribute);
		if (share <= 0) {
			instance.removeModifier(id);
		} else {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, -share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}
