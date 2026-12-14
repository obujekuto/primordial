package obujekuto.primordial.temperature;

import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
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

/**
 * Every second each player's body temperature moves toward the temperature around them, slowed by the insulation
 * they wear, and the body's state slows them or drains hunger.
 */
public final class BodyTemperature {
	public static final TagKey<Block> HEAT_SOURCES = TagKey.create(Registries.BLOCK, Primordial.id("heat_source"));
	private static final int HEAT_RANGE = 5;
	private static final Identifier COLD_SPEED = Primordial.id("cold_speed");
	private static final Identifier COLD_MINING = Primordial.id("cold_mining");
	private static final Identifier HOT_ATTACK = Primordial.id("hot_attack");
	private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private BodyTemperature() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0 || !PrimordialConfig.get().systems().temperature()) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!player.isSpectator() && !player.isCreative()) {
					tick(player);
				}
			}
		});
		Sidebar.addLine("temperature", Component.literal("Temperature"), player -> {
			if (!PrimordialConfig.get().systems().temperature()) {
				return Optional.empty();
			}
			TemperatureState state = state(player);
			return Optional.of(Component.literal(state.label()).withStyle(state.color()));
		});
		Sidebar.addLine("insulation", Component.literal("Insulation"), player -> PrimordialConfig.get().systems().temperature()
				? Optional.of(Component.literal(Math.round(insulation(player) * 100) + "%"))
				: Optional.empty());
	}

	public static TemperatureState state(ServerPlayer player) {
		return TemperatureState.of(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), PrimordialConfig.get().temperature());
	}

	/** One second: the body follows the environment, then the state's effects are applied. */
	public static void tick(ServerPlayer player) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		double insulation = insulation(player);
		double body = TemperatureModel.step(data.temperature(), environment(player, insulation), insulation, config.temperatureSpeed());
		player.setAttached(PrimordialData.PLAYER, data.withTemperature(body));

		TemperatureState state = TemperatureState.of(body, config);
		boolean cold = state == TemperatureState.COLD || state == TemperatureState.FREEZING;
		boolean hot = state == TemperatureState.HOT || state == TemperatureState.HEAT_STROKE;
		slow(player, Attributes.MOVEMENT_SPEED, COLD_SPEED, cold ? config.coldSlowness() : 0);
		slow(player, Attributes.BLOCK_BREAK_SPEED, COLD_MINING, cold ? config.coldMiningSlowness() : 0);
		slow(player, Attributes.ATTACK_SPEED, HOT_ATTACK, hot ? config.hotAttackSlowness() : 0);
		if (state != TemperatureState.COMFORTABLE) {
			player.causeFoodExhaustion((float) config.hungerDrain());
		}
	}

	/** Worn insulation as a share, from each piece's points plus its Insulated modifier. */
	public static double insulation(ServerPlayer player) {
		var config = PrimordialConfig.get();
		int points = 0;
		for (EquipmentSlot slot : WORN) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				points += config.insulation().getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 0);
				points += (int) Math.round(ItemEffects.value(stack, "insulated"));
			}
		}
		return TemperatureModel.insulation(points, config.temperature().insulationK());
	}

	/** The temperature around the player (coredoc section 8), before the season, which comes with seasons. */
	public static double environment(ServerPlayer player, double insulation) {
		TemperatureConfig config = PrimordialConfig.get().temperature();
		ServerLevel level = player.level();
		BlockPos pos = player.blockPosition();
		Biome biome = level.getBiome(pos).value();
		boolean sky = level.canSeeSky(pos);
		boolean dryHot = !biome.hasPrecipitation() && biome.getBaseTemperature() >= 2.0f;

		double temperature = level.dimension() == Level.NETHER ? config.envNether() : TemperatureModel.biome(biome.getBaseTemperature(), config);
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
			temperature -= temperature * config.envUndergroundPull();
		}
		temperature += heatSource(level, pos, config);
		if (player.isInWater()) {
			temperature += config.envWater();
		}
		if (temperature > 0) {
			temperature += config.envInsulationHeat() * insulation;
		}
		return temperature;
	}

	/** The nearest lit heat source within 5 blocks warms by up to env_heat_source, less with distance. */
	private static double heatSource(ServerLevel level, BlockPos center, TemperatureConfig config) {
		double nearest = Double.MAX_VALUE;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-HEAT_RANGE, -HEAT_RANGE, -HEAT_RANGE), center.offset(HEAT_RANGE, HEAT_RANGE, HEAT_RANGE))) {
			BlockState state = level.getBlockState(pos);
			if (state.is(HEAT_SOURCES) && state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) {
				nearest = Math.min(nearest, Math.sqrt(pos.distSqr(center)));
			}
		}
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
