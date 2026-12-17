package obujekuto.primordial.hud;

import obujekuto.primordial.season.Seasons;
import obujekuto.primordial.season.Season;
import java.util.HashMap;
import java.util.List;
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
import net.minecraft.resources.ResourceKey;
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
	private record Place(long zone, String name, String category) {
	}

	private static final List<TagKey<Biome>> CATEGORY_TAGS = ZoneNames.CATEGORIES.stream()
			.map(category -> TagKey.create(Registries.BIOME, Primordial.id("zone_name/" + category))).toList();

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
		Sidebar.addLine("zone", player -> place(player).map(p -> new Sidebar.Entry(name(p.place(), p.zone()), range(player, p.zone()))));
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
			Holder<Biome> biome = here.is(CAVE) ? here
					: player.level().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, Identifier.parse(zone.biome())));
			String category = "";
			for (int i = 0; i < CATEGORY_TAGS.size(); i++) {
				if (biome.is(CATEGORY_TAGS.get(i))) {
					category = ZoneNames.CATEGORIES.get(i);
					break;
				}
			}
			return new Located(zone, new Place(zone.id(), biome.getRegisteredName(), category));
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
				? Component.literal("Discovered: ").append(name(located.place(), located.zone())).withStyle(ChatFormatting.GOLD)
				: name(located.place(), located.zone());
		Component range = range(player, located.zone());
		MutableComponent subtitle = Component.literal("Level ").withStyle(range.getStyle()).append(range);
		Season season = Seasons.current(player.level());
		if (season != null && player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
			subtitle.append(Component.literal(" · " + season.label()).withStyle(ChatFormatting.GRAY));
		}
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

	/** "Lush Forest": the biome's name after its category's difficulty word for the zone's level. */
	private static MutableComponent name(Place place, Zone zone) {
		String adjective = PrimordialConfig.get().zoneNames().adjective(place.category(), (zone.minLevel() + zone.maxLevel()) / 2,
				PrimordialConfig.get().player().maxLevel());
		MutableComponent biome = Component.translatable(Identifier.parse(place.name()).toLanguageKey("biome"));
		return adjective.isEmpty() || place.name().equals("minecraft:the_end") ? biome : Component.literal(adjective + " ").append(biome);
	}

	/** "24–29", colored by danger for the player. */
	/** The zone's level range, colored by its top level; a zone whose bottom is a fair fight is never red. */
	private static Component range(ServerPlayer player, Zone zone) {
		LevelDifference top = LevelDifference.of(zone.maxLevel(), player.experienceLevel);
		if (top == LevelDifference.RED && LevelDifference.of(zone.minLevel(), player.experienceLevel).compareTo(LevelDifference.YELLOW) <= 0) {
			top = LevelDifference.ORANGE;
		}
		return Component.literal(zone.minLevel() + "–" + zone.maxLevel()).withStyle(top.color());
	}
}
