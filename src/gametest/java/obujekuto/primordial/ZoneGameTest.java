package obujekuto.primordial;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.ChunkPos;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.level.zone.Zone;
import obujekuto.primordial.level.zone.ZoneBuilder;
import obujekuto.primordial.level.zone.Zones;

public class ZoneGameTest {
	static final class MemoryStore implements ZoneBuilder.Store {
		final Map<Long, Long> chunks = new HashMap<>();
		final Map<Long, Zone> zones = new HashMap<>();

		@Override
		public long zoneOf(long chunk) {
			return chunks.getOrDefault(chunk, ZoneBuilder.NONE);
		}

		@Override
		public void put(long chunk, long zoneId) {
			chunks.put(chunk, zoneId);
		}

		@Override
		public Zone zone(long id) {
			return zones.get(id);
		}

		@Override
		public void putZone(Zone zone) {
			zones.put(zone.id(), zone);
		}
	}

	@GameTest
	public void rebuildingGivesTheSameZonesQuickly(GameTestHelper helper) {
		ChunkPos center = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO));
		MemoryStore first = new MemoryStore();
		MemoryStore second = new MemoryStore();
		ZoneBuilder firstBuilder = Zones.builder(helper.getLevel(), first);
		ZoneBuilder secondBuilder = Zones.builder(helper.getLevel(), second);

		long start = System.nanoTime();
		for (int dx = 0; dx < 32; dx++) {
			for (int dz = 0; dz < 32; dz++) {
				firstBuilder.zoneOf(center.x() + dx, center.z() + dz);
			}
		}
		double msPerChunk = (System.nanoTime() - start) / 1e6 / 1024;
		for (int dx = 31; dx >= 0; dx--) {
			for (int dz = 31; dz >= 0; dz--) {
				long chunk = ZoneBuilder.pack(center.x() + dx, center.z() + dz);
				secondBuilder.zoneOf(center.x() + dx, center.z() + dz);
				helper.assertValueEqual(second.zone(second.zoneOf(chunk)), first.zone(first.zoneOf(chunk)), Component.literal("zone of chunk " + dx + "," + dz));
			}
		}
		Primordial.LOGGER.info("Zones for 32x32 chunks: {} ms per chunk", String.format("%.3f", msPerChunk));
		helper.assertTrue(msPerChunk < 5, Component.literal(msPerChunk + " ms per chunk"));
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void mobsRollWithinTheirZone(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		ChunkPos chunk = ChunkPos.containing(helper.absolutePos(pos));
		helper.succeedWhen(() -> {
			Zone zone = Zones.zoneAt(helper.getLevel(), chunk.x(), chunk.z()).orElse(null);
			helper.assertTrue(zone != null, Component.literal("zone worked out"));
			Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, pos);
			int level = zombie.getAttached(PrimordialData.MOB).level();
			int bonus = MobLevels.depthBonus(zombie.getBlockY());
			helper.assertTrue(level >= Math.min(80, zone.minLevel() + bonus) && level <= Math.min(80, zone.maxLevel() + bonus),
					Component.literal("level " + level + " outside " + zone));
		});
	}
}
