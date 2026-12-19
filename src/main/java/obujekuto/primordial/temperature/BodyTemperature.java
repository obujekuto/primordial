package obujekuto.primordial.temperature;

import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.season.SeasonalBiomes;
import obujekuto.primordial.season.Seasons;

/**
 * Every second each player's wetness rises or dries, and their body temperature (°C) moves toward the temperature
 * they feel: the environment after their insulation and wetness. The body's state slows them, drains hunger, and at
 * the extremes freezes them or gives them heat stroke.
 */
public final class BodyTemperature {
	public static final TagKey<Block> HEAT_SOURCES = TagKey.create(Registries.BLOCK, Primordial.id("heat_source"));
	private static final int HEAT_RANGE = 5;
	private static final Identifier COLD_SPEED = Primordial.id("cold_speed");
	private static final Identifier COLD_MINING = Primordial.id("cold_mining");
	private static final Identifier HOT_ATTACK = Primordial.id("hot_attack");
	/** Effects from the body's state last a little past the next second's refresh. */
	private static final int EFFECT_TICKS = 60;
	private static final Map<ServerPlayer, Integer> HEAT_STROKE_TICKS = new WeakHashMap<>();
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	/** Insulation points at which a Freezing hit is shortest: twice a full leather set. */
	private static final double FULL_INSULATION = 100;
	/** The temperature each player felt at their last tick, for the sidebar. */
	private static final Map<ServerPlayer, Double> FEELS_LIKE = new WeakHashMap<>();

	private BodyTemperature() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!server.tickRateManager().runsNormally() || !PrimordialConfig.get().systems().temperature()) {
				return;
			}
			// each player once a second, spread over the second
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if ((server.getTickCount() + player.getUUID().hashCode()) % 20 == 0 && !player.isSpectator() && !player.isCreative()) {
					tick(player);
				}
			}
		});
		Sidebar.addLine("temperature", Component.literal("Temperature"), player -> {
			if (!PrimordialConfig.get().systems().temperature()) {
				return Optional.empty();
			}
			TemperatureState state = state(player);
			double feelsLike = FEELS_LIKE.getOrDefault(player, player.getAttachedOrCreate(PrimordialData.PLAYER).temperature());
			return Optional.of(Component.literal(Math.round(feelsLike) + "°C ").append(Component.literal(state.label()).withStyle(state.color())));
		});
		Sidebar.addLine("wetness", Component.literal("Wetness"), player -> {
			double wetness = player.getAttachedOrCreate(PrimordialData.PLAYER).wetness();
			WetnessState state = WetnessState.of(wetness, PrimordialConfig.get().temperature());
			return PrimordialConfig.get().systems().temperature() && state != WetnessState.DRY
					? Optional.of(Component.literal(state.label() + " " + Math.round(wetness) + "%"))
					: Optional.empty();
		});
		Sidebar.addLine("insulation", Component.literal("Insulation"), player -> PrimordialConfig.get().systems().temperature()
				? Optional.of(Component.literal(String.format("%+d°C", Math.round(effectiveInsulation(player)))))
				: Optional.empty());
	}

	public static TemperatureState state(ServerPlayer player) {
		return TemperatureState.of(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), PrimordialConfig.get().temperature());
	}

	/** One second: wetness changes, the body follows the environment, then the state's effects are applied. */
	public static void tick(ServerPlayer player) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		double heat = heatSource(player);
		double wetness = Math.clamp(data.wetness() + wetnessChange(player, heat), 0, 100);
		int points = insulation(player);
		double warmth = Math.max(0, points) * WetnessState.of(wetness, config).insulationMultiplier(config);
		double feelsLike = TemperatureModel.feelsLike(environment(player, heat), warmth, Math.max(0, -points), config.comfortable(),
				config.envInsulationHeat());
		FEELS_LIKE.put(player, feelsLike);
		double body = TemperatureModel.step(data.temperature(), feelsLike, config.temperatureSpeed() * (player.isInWater() ? config.waterSpeed() : 1));
		if (body > data.temperature() && player.hasEffect(MobEffects.FREEZING)) {
			body -= (body - data.temperature()) * config.freezingSlowsWarming();
		}
		player.setAttached(PrimordialData.PLAYER, data.withTemperature(body).withWetness(wetness));

		TemperatureState state = TemperatureState.of(body, config);
		boolean cold = state == TemperatureState.COLD || state == TemperatureState.FREEZING;
		boolean hot = state == TemperatureState.HOT;
		slow(player, Attributes.MOVEMENT_SPEED, COLD_SPEED, cold ? config.coldSlowness() : 0);
		slow(player, Attributes.BLOCK_BREAK_SPEED, COLD_MINING, cold ? config.coldMiningSlowness() : 0);
		slow(player, Attributes.ATTACK_SPEED, HOT_ATTACK, hot ? config.hotAttackSlowness() : 0);
		if (state != TemperatureState.COMFORTABLE) {
			player.causeFoodExhaustion((float) config.hungerDrain());
		}
		if (body <= config.freezingDamageAt()) {
			player.addEffect(new MobEffectInstance(MobEffects.FREEZING, EFFECT_TICKS));
		}
		heatStroke(player, body, body >= config.heatStrokeAt(), config);
	}

	/**
	 * Heat stroke: Blindness at once, then after heat_stroke_delay ticks damage every heat_stroke_interval, from
	 * heat_stroke_min growing with the body's heat, never above heat_stroke_max. Fire and lava hurt instead.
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
		double heat = (body - config.heatStrokeAt()) / Math.max(1, 100 - config.heatStrokeAt());
		double damage = (config.heatStrokeMin() + (config.heatStrokeMax() - config.heatStrokeMin()) * heat) * config.temperatureDamage();
		player.hurtServer(player.level(), player.damageSources().dryOut(), (float) Math.min(damage, config.heatStrokeMax()));
	}

	/** Freeze damage to players follows the preset's temperature damage. */
	public static float scaleColdDamage(float amount, LivingEntity victim, DamageSource source) {
		return victim instanceof ServerPlayer && source.is(DamageTypes.FREEZE)
				? (float) (amount * PrimordialConfig.get().temperature().temperatureDamage())
				: amount;
	}

	/** A Freezing hit on a player chills the body and lasts less the better they're insulated. */
	public static int freezingHit(LivingEntity victim, int ticks) {
		if (!(victim instanceof ServerPlayer player) || !PrimordialConfig.get().systems().temperature()) {
			return ticks;
		}
		TemperatureConfig config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		player.setAttached(PrimordialData.PLAYER, data.withTemperature(Math.max(-100, data.temperature() + config.freezingHitChill())));
		return (int) Math.round(ticks * (1 - config.freezingInsulation() * Math.clamp(effectiveInsulation(player) / FULL_INSULATION, 0, 1)));
	}

	/** Insulation points after the wetness multiplier, negative when Drenched; heat shield points are negative and stay dry. */
	public static double effectiveInsulation(ServerPlayer player) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		double wetness = player.getAttachedOrCreate(PrimordialData.PLAYER).wetness();
		int points = insulation(player);
		return points < 0 ? points : points * WetnessState.of(wetness, config).insulationMultiplier(config);
	}

	/**
	 * Wetness gained this second from water, rain and powder snow, slowed by Waterproof; or, with nothing wetting
	 * the player, lost to drying, faster by a heat source or in warmth and with Quick-drying.
	 */
	public static double wetnessChange(ServerPlayer player) {
		return wetnessChange(player, heatSource(player));
	}

	/** {@link #wetnessChange(ServerPlayer)} with the heat source warmth already worked out. */
	private static double wetnessChange(ServerPlayer player, double heatSource) {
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
			repellent *= 1 - ItemEffects.value(stack, "water_repellent");
			drying += ItemEffects.value(stack, "quick_drying");
		}
		if (gain > 0) {
			return gain * config.wetnessGain() * repellent;
		}
		double heat = config.envHeatSource() > 0 ? heatSource / config.envHeatSource() : 0;
		double warmth = Math.max(0, environment(player, heatSource)) / 10;
		return -(config.dryNatural() + config.dryHeatSource() * heat + config.dryWarmth() * warmth) * drying;
	}

	/** Worn insulation points, 1 °C each; negative points are a heat shield. */
	public static int insulation(ServerPlayer player) {
		int points = 0;
		for (EquipmentSlot slot : WORN) {
			points += points(player.getItemBySlot(slot));
		}
		return points;
	}

	/** One piece's insulation points: the item's own, plus its Insulated and minus its Permeable modifier. */
	public static int points(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		return PrimordialConfig.get().insulation().getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 0)
				+ (int) Math.round(ItemEffects.value(stack, "insulated") - ItemEffects.value(stack, "permeable"));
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
		Holder<Biome> base = SeasonalBiomes.base(level, here);
		float baseTemperature = base.value().getBaseTemperature();
		boolean sky = level.canSeeSky(pos);
		boolean dryHot = !biome.hasPrecipitation() && baseTemperature >= 2.0f;

		double temperature = level.dimension() == Level.NETHER ? config.envNether()
				: level.dimension() == Level.END ? config.envEnd()
				: base.unwrapKey().map(key -> PrimordialConfig.get().biomes().get(key.identifier().toString())).orElse(null) instanceof Double listed
						? listed : TemperatureModel.biome(baseTemperature, config);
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
		if (pos.getY() < 40 && !sky && level.dimension() == Level.OVERWORLD) {
			temperature += (config.comfortable() - temperature) * config.envUndergroundPull();
		}
		temperature = Math.max(temperature, Math.min(temperature + heatSource, config.heatSourceMaxC()));
		if (player.isInWater()) {
			temperature += config.envWater();
		}
		return temperature;
	}

	public static double heatSource(ServerPlayer player) {
		return heatSource(player.level(), player.blockPosition(), PrimordialConfig.get().temperature());
	}

	/**
	 * The nearest lit heat source within 5 blocks warms by up to env_heat_source, less with distance; environment()
	 * stops it at heat_source_max_c. Chunk sections without any heat source block are skipped whole.
	 */
	public static double heatSource(ServerLevel level, BlockPos center, TemperatureConfig config) {
		double nearestSqr = Double.MAX_VALUE;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int minX = center.getX() - HEAT_RANGE, maxX = center.getX() + HEAT_RANGE;
		int minY = Math.max(level.getMinY(), center.getY() - HEAT_RANGE), maxY = Math.min(level.getMaxY(), center.getY() + HEAT_RANGE);
		int minZ = center.getZ() - HEAT_RANGE, maxZ = center.getZ() + HEAT_RANGE;
		for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
			for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null) {
					continue;
				}
				for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
					LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
					if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(HEAT_SOURCES))) {
						continue;
					}
					for (int x = Math.max(minX, cx << 4); x <= Math.min(maxX, (cx << 4) + 15); x++) {
						for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
							for (int z = Math.max(minZ, cz << 4); z <= Math.min(maxZ, (cz << 4) + 15); z++) {
								BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
								if (state.is(HEAT_SOURCES) && state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) {
									nearestSqr = Math.min(nearestSqr, pos.set(x, y, z).distSqr(center));
								}
							}
						}
					}
				}
			}
		}
		double nearest = Math.sqrt(nearestSqr);
		return nearest > HEAT_RANGE + 1 ? 0 : config.envHeatSource() * (1 - Math.max(0, nearest - 1) / HEAT_RANGE);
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
