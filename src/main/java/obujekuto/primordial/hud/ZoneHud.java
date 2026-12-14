package obujekuto.primordial.hud;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.LevelDifference;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.level.zone.Zone;
import obujekuto.primordial.level.zone.Zones;

/** The Level and Zone sidebar lines, and the banner shown on entering a zone. */
public final class ZoneHud {
	/** Underground biomes whose own name is shown instead of the surface zone's. */
	public static final TagKey<Biome> CAVE = TagKey.create(Registries.BIOME, Primordial.id("cave"));
	private static final int CHECK_TICKS = 10;

	/** A place the banner names: a zone, seen from the surface or from a cave biome under it. */
	private record Place(long zone, String name) {
	}

	private static final class Tracker {
		Place current;
		long enteredTick;
		boolean announced;
		final Map<Place, Long> lastShown = new HashMap<>();
	}

	private static final Map<UUID, Tracker> TRACKERS = new HashMap<>();

	private ZoneHud() {
	}

	public static void register() {
		Sidebar.addLine("level", Component.literal("Level"), player -> Optional.of(Component.literal(String.valueOf(player.experienceLevel))));
		Sidebar.addLine("zone", player -> place(player).map(p -> new Sidebar.Entry(name(p.place()), range(player, p.zone()))));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> TRACKERS.remove(handler.player.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % CHECK_TICKS == 0) {
				server.getPlayerList().getPlayers().forEach(player -> track(player, server.getTickCount()));
			}
		});
	}

	private record Located(Zone zone, Place place) {
	}

	private static Optional<Located> place(ServerPlayer player) {
		ChunkPos chunk = player.chunkPosition();
		return Zones.zoneAt(player.level(), chunk.x(), chunk.z()).map(zone -> {
			Holder<Biome> here = player.level().getBiome(player.blockPosition());
			String name = here.is(CAVE) ? here.getRegisteredName() : zone.biome();
			return new Located(zone, new Place(zone.id(), name));
		});
	}

	private static void track(ServerPlayer player, long tick) {
		Tracker tracker = TRACKERS.computeIfAbsent(player.getUUID(), id -> new Tracker());
		Optional<Located> located = place(player);
		if (located.isEmpty()) {
			return;
		}
		Place place = located.get().place();
		if (!place.equals(tracker.current)) {
			tracker.current = place;
			tracker.enteredTick = tick;
			tracker.announced = false;
		}
		var levels = PrimordialConfig.get().levels();
		if (tracker.announced || tick - tracker.enteredTick < levels.bannerDelay() * 20L) {
			return;
		}
		tracker.announced = true;
		Long last = tracker.lastShown.get(place);
		if (last != null && tick - last < levels.bannerCooldown() * 60L * 20L) {
			return;
		}
		tracker.lastShown.put(place, tick);
		announce(player, located.get());
	}

	private static void announce(ServerPlayer player, Located located) {
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		boolean discovered = !data.discoveredZones().contains(located.zone().id());
		if (discovered) {
			player.setAttached(PrimordialData.PLAYER, data.withDiscovered(located.zone().id()));
		}
		MutableComponent title = discovered
				? Component.literal("Discovered: ").append(name(located.place())).withStyle(ChatFormatting.GOLD)
				: name(located.place());
		Component range = range(player, located.zone());
		Component subtitle = Component.literal("Level ").withStyle(range.getStyle()).append(range);
		switch (PrimordialConfig.get().hud().bannerMode()) {
			case TITLE -> {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
				player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
				player.connection.send(new ClientboundSetTitleTextPacket(title));
			}
			case ACTIONBAR -> player.connection.send(new ClientboundSetActionBarTextPacket(title.copy().append(" · ").append(subtitle)));
			case OFF -> {
			}
		}
	}

	private static MutableComponent name(Place place) {
		return Component.translatable(Identifier.parse(place.name()).toLanguageKey("biome"));
	}

	/** "24–29", shifted by the depth bonus where the player stands, colored by danger for the player. */
	private static Component range(ServerPlayer player, Zone zone) {
		int bonus = MobLevels.depthBonus(player.getBlockY());
		int maxLevel = PrimordialConfig.get().player().maxLevel();
		int min = Math.min(maxLevel, zone.minLevel() + bonus);
		int max = Math.min(maxLevel, zone.maxLevel() + bonus);
		return Component.literal(min + "–" + max)
				.withStyle(LevelDifference.of(max, player.experienceLevel).color());
	}
}
