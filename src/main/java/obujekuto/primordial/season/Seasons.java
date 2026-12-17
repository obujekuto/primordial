package obujekuto.primordial.season;

import obujekuto.primordial.player.Tips;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.hud.Sidebar;
import obujekuto.primordial.temperature.BodyTemperature;

/**
 * The server-wide season, counted from the overworld clock, so it is saved with the world. Winter stops outdoor
 * crops and breeding and brings more monsters at night; spring grows crops faster and gives twins; autumn harvests
 * give a bonus crop. A greenhouse (a roof and a heat source within 5 blocks) grows at the spring speed all year.
 */
public final class Seasons {
	private static float clockRate = Float.NaN;

	private Seasons() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> clockRate = Float.NaN);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer serverPlayer && entity instanceof Animal animal && !animal.isBaby()
					&& animal.isFood(player.getItemInHand(hand)) && current(level) == Season.WINTER) {
				Tips.oncePerSession(serverPlayer, "winter_breeding", Component.literal("Animals don't breed in winter"));
			}
			return InteractionResult.PASS;
		});
		Sidebar.addLine("season", Component.literal("Season"), player -> {
			if (!PrimordialConfig.get().systems().seasons()) {
				return Optional.empty();
			}
			long day = day(player.level());
			int days = PrimordialConfig.get().seasons().seasonDays();
			return Optional.of(Component.literal(Season.of(day, days).label() + ", day " + Season.dayOfSeason(day, days) + "/" + days));
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0 && server.tickRateManager().runsNormally()) {
				updateDayLength(server);
			}
		});
		LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
			BlockState state = context.getOptional(LootContextParams.BLOCK_STATE);
			if (state != null && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && !drops.isEmpty()
					&& current(context.getLevel()) == Season.AUTUMN
					&& context.getRandom().nextDouble() < PrimordialConfig.get().seasons().autumnHarvestBonus()) {
				ItemStack produce = drops.stream().filter(stack -> stack.getItem() != crop.asItem()).findFirst().orElse(drops.getFirst());
				drops.add(produce.copyWithCount(1));
			}
		});
	}

	/** Days since the world began, from the overworld clock. */
	public static long day(Level level) {
		return level.getOverworldClockTime() / 24000;
	}

	/** The current season, or null when seasons are off. */
	public static Season current(Level level) {
		return PrimordialConfig.get().systems().seasons() ? Season.of(day(level), PrimordialConfig.get().seasons().seasonDays()) : null;
	}

	/** The season's temperature offset, outdoors in the overworld. */
	public static double temperature(Level level) {
		Season season = current(level);
		return season == null || level.dimension() != Level.OVERWORLD ? 0 : season.temperature(PrimordialConfig.get().temperature());
	}

	/**
	 * How fast a crop grows here, as a share of vanilla: greenhouses at spring speed, other roofed crops at normal
	 * speed except in winter, outdoor crops by season.
	 */
	public static double cropGrowth(ServerLevel level, BlockPos pos) {
		Season season = current(level);
		if (season == null || level.dimension() != Level.OVERWORLD) {
			return 1;
		}
		SeasonsConfig config = PrimordialConfig.get().seasons();
		if (!level.canSeeSky(pos) && BodyTemperature.heatSource(level, pos, PrimordialConfig.get().temperature()) > 0) {
			return config.springCropGrowth();
		}
		return switch (season) {
			case WINTER -> config.winterCropGrowth();
			case SPRING -> level.canSeeSky(pos) ? config.springCropGrowth() : 1;
			default -> 1;
		};
	}

	/** Moves the overworld clock forward by whole days, for testing. */
	public static void skipDays(MinecraftServer server, int days) {
		server.clockManager().addTicks(overworldClock(server), days * 24000);
	}

	private static Holder<WorldClock> overworldClock(MinecraftServer server) {
		return server.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
	}

	private static void updateDayLength(MinecraftServer server) {
		Season season = current(server.overworld());
		boolean daytime = server.overworld().getOverworldClockTime() % 24000 < 12000;
		float rate = season != null && PrimordialConfig.get().seasons().seasonalDayLength() ? season.clockRate(daytime) : 1;
		if (rate != clockRate) {
			server.clockManager().setRate(overworldClock(server), rate);
			clockRate = rate;
		}
	}

}
