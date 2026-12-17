package obujekuto.primordial.level.zone;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.level.LevelsConfig;
import obujekuto.primordial.level.MobLevels;

/**
 * Zones of every dimension. They are worked out on one background thread for the chunks around each player,
 * ahead of the mobs that spawn there, and cached on disk.
 */
public final class Zones {
	/** Biomes that never become zones of their own (rivers, beaches). */
	public static final TagKey<Biome> EDGE = TagKey.create(Registries.BIOME, Primordial.id("zone_edge"));
	/** Rarer biomes get higher levels than common ones at the same distance. */
	private static final TagKey<Biome> UNCOMMON = TagKey.create(Registries.BIOME, Primordial.id("zone_bonus/uncommon"));
	private static final TagKey<Biome> RARE = TagKey.create(Registries.BIOME, Primordial.id("zone_bonus/rare"));
	private static final TagKey<Biome> VERY_RARE = TagKey.create(Registries.BIOME, Primordial.id("zone_bonus/very_rare"));
	/** Chunks around each player whose zones are kept ready; mobs spawn within 8 chunks. */
	private static final int RADIUS = 9;
	private static final long SLOW_MILLIS = 250;

	private static final Map<ResourceKey<Level>, LevelZones> LEVELS = new ConcurrentHashMap<>();
	private static ThreadPoolExecutor worker;

	private Zones() {
	}

	private record LevelZones(ZoneStorage storage, ZoneBuilder builder, Set<Long> pending) {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
				new LinkedBlockingQueue<>(), runnable -> {
			Thread thread = new Thread(runnable, "Primordial zones");
			thread.setDaemon(true);
			return thread;
		}));
		ServerLifecycleEvents.SERVER_STOPPING.register(Zones::stop);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				ChunkPos center = player.chunkPosition();
				for (int dx = -RADIUS; dx <= RADIUS; dx++) {
					for (int dz = -RADIUS; dz <= RADIUS; dz++) {
						request(player.level(), center.x() + dx, center.z() + dz);
					}
				}
			}
		});
	}

	/** The chunk's zone, if it has been worked out and loaded. Asks for it otherwise. */
	public static Optional<Zone> zoneAt(ServerLevel level, int chunkX, int chunkZ) {
		Zone zone = zones(level).storage().loadedZoneAt(ZoneBuilder.pack(chunkX, chunkZ));
		if (zone == null) {
			request(level, chunkX, chunkZ);
		}
		return Optional.ofNullable(zone);
	}

	/** Works out or loads the chunk's zone on the zone thread, so the server thread never waits for files. */
	public static void request(ServerLevel level, int chunkX, int chunkZ) {
		LevelZones zones = zones(level);
		long chunk = ZoneBuilder.pack(chunkX, chunkZ);
		if (worker == null || zones.storage().loadedZoneAt(chunk) != null || !zones.pending().add(chunk)) {
			return;
		}
		worker.execute(() -> {
			try {
				long start = System.nanoTime();
				zones.storage().zone(zones.builder().zoneOf(chunkX, chunkZ));
				long millis = (System.nanoTime() - start) / 1_000_000;
				if (millis > SLOW_MILLIS) {
					Primordial.LOGGER.info("Working out the zone of chunk {}, {} took {} ms", chunkX, chunkZ, millis);
				}
				if (worker.getQueue().isEmpty()) {
					zones.storage().flush();
				}
			} catch (Exception e) {
				Primordial.LOGGER.error("Working out the zone of chunk {}, {} in {} failed", chunkX, chunkZ, level.dimension().identifier(), e);
			} finally {
				zones.pending().remove(chunk);
			}
		});
	}

	/** Everything that changes how zones come out; a cache built with other values is rebuilt. */
	public static List<Integer> settings(PrimordialConfig all) {
		LevelsConfig config = all.levels();
		return List.of(ZoneBuilder.VERSION, config.zoneMinWidth(), config.zoneMaxWidth(), config.zoneMinChunks(), config.zoneMaxChunks(),
				config.zoneBonusUncommon(), config.zoneBonusRare(), config.zoneBonusVeryRare(), config.overworldBase(), config.overworldDistance(),
				config.netherBase(), config.netherDistance(), config.endBase(), config.endDistance(), all.player().maxLevel());
	}

	/** Forgets every cached zone, so they are worked out again with the current settings. */
	public static void rebuild() {
		if (worker == null) {
			return;
		}
		Map<ResourceKey<Level>, LevelZones> levels = Map.copyOf(LEVELS);
		LEVELS.clear();
		worker.execute(() -> levels.values().forEach(zones -> {
			try {
				zones.storage().clear();
			} catch (IOException e) {
				Primordial.LOGGER.error("Clearing the zone cache failed", e);
			}
		}));
	}

	private static void stop(MinecraftServer server) {
		if (worker != null) {
			worker.shutdownNow();
			try {
				worker.awaitTermination(30, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			worker = null;
		}
		for (LevelZones zones : LEVELS.values()) {
			try {
				zones.storage().flush();
			} catch (IOException e) {
				Primordial.LOGGER.error("Saving the zone cache failed", e);
			}
		}
		LEVELS.clear();
	}

	private static LevelZones zones(ServerLevel level) {
		return LEVELS.computeIfAbsent(level.dimension(), key -> create(level));
	}

	/** A builder that samples the world generator's own biome map: the same on every server with the same seed. */
	public static ZoneBuilder builder(ServerLevel level, ZoneBuilder.Store store) {
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		RandomState randomState = level.getChunkSource().randomState();
		NoiseBiomeResolver biomes = generator.getBiomeSource().createUncachedResolver(randomState);
		boolean surface = level.dimension() == Level.OVERWORLD;
		LevelsConfig config = PrimordialConfig.get().levels();
		ZoneBuilder.Sampler sampler = (chunkX, chunkZ) -> {
			int x = chunkX * 16 + 8;
			int z = chunkZ * 16 + 8;
			int y = surface
					? generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState)
					: generator.getSeaLevel();
			Holder<Biome> biome = biomes.getNoiseBiome(x >> 2, y >> 2, z >> 2);
			int bonus = biome.is(VERY_RARE) ? config.zoneBonusVeryRare() : biome.is(RARE) ? config.zoneBonusRare()
					: biome.is(UNCOMMON) ? config.zoneBonusUncommon() : 0;
			return new ZoneBuilder.Biome(biome.getRegisteredName(), biome.is(EDGE), bonus);
		};
		ResourceKey<Level> dimension = level.dimension();
		ZoneBuilder.Curve curve = (chunkX, chunkZ) -> MobLevels.curveLevel(dimension, chunkX * 16 + 8, chunkZ * 16 + 8);
		var settings = new ZoneBuilder.Settings(config.zoneMinWidth(), config.zoneMaxWidth(), config.zoneMinChunks(),
				config.zoneMaxChunks(), PrimordialConfig.get().player().maxLevel());
		return new ZoneBuilder(sampler, curve, store, settings);
	}

	private static LevelZones create(ServerLevel level) {
		var id = level.dimension().identifier();
		Path dir = level.getServer().getWorldPath(LevelResource.DATA).resolve("primordial/zones").resolve(id.getNamespace()).resolve(id.getPath());
		ZoneStorage storage = new ZoneStorage(dir, settings(PrimordialConfig.get()).hashCode());
		return new LevelZones(storage, builder(level, storage), ConcurrentHashMap.newKeySet());
	}
}
