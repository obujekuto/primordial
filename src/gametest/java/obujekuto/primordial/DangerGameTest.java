package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.Danger;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.rarity.Rarity;

public class DangerGameTest {
	@GameTest
	public void timeSpentSettlesAChunk(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		var chunk = level.getChunkAt(pos);
		long before = chunk.getInhabitedTime();
		chunk.setInhabitedTime(0);
		helper.assertValueEqual(Danger.at(level, pos), Danger.inSpawnArea(level, pos) ? 0.0 : 1.0, Component.literal("a fresh chunk is wild"));
		chunk.setInhabitedTime(5 * 72_000L);
		helper.assertTrue(Danger.at(level, pos) <= 0.5 + 1e-9, Component.literal("five hours in, half settled: " + Danger.at(level, pos)));
		chunk.setInhabitedTime(100 * 72_000L);
		helper.assertValueEqual(Danger.at(level, pos), 0.0, Component.literal("settled"));
		chunk.setInhabitedTime(before);
		helper.assertTrue(Danger.inSpawnArea(level, level.getRespawnData().pos()), Component.literal("world spawn is in the spawn area"));
		helper.succeed();
	}

	@GameTest
	public void madeMobsStayCommon(GameTestHelper helper) {
		var level = helper.getLevel();
		for (EntitySpawnReason reason : List.of(EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.SPAWNER, EntitySpawnReason.COMMAND,
				EntitySpawnReason.BREEDING)) {
			Zombie zombie = EntityTypes.ZOMBIE.spawn(level, helper.absolutePos(new BlockPos(1, 2, 1)), reason);
			helper.assertValueEqual(zombie.getAttached(PrimordialData.MOB), MobData.COMMON, Component.literal(reason + " zombie"));
			helper.assertFalse(zombie.hasCustomName(), Component.literal(reason + " zombie has no nameplate"));
		}
		helper.succeed();
	}

	@GameTest
	public void rareMobsNeverDespawn(GameTestHelper helper) {
		// test spawns are always persistent, so these stay out of the world
		Zombie common = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.NATURAL);
		MobRarity.assign(common, MobData.COMMON);
		helper.assertFalse(common.isPersistenceRequired(), Component.literal("Common despawns"));
		Zombie rare = EntityTypes.ZOMBIE.create(helper.getLevel(), EntitySpawnReason.NATURAL);
		MobRarity.assign(rare, new MobData(Rarity.RARE, List.of()));
		helper.assertTrue(rare.isPersistenceRequired(), Component.literal("Rare stays"));
		helper.succeed();
	}

	@GameTest
	public void legendaryMobsGetANameAndStay(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of()));
		String name = zombie.getAttached(PrimordialData.MOB).name().orElseThrow();
		helper.assertTrue(name.contains(", the "), Component.literal("generated name " + name));
		helper.assertValueEqual(zombie.getCustomName().getString(), name, Component.literal("nameplate"));
		helper.assertValueEqual(zombie.getMaxHealth(), 20f * 6, Component.literal("Legendary health"));
		helper.succeed();
	}

	@GameTest
	public void aFullRegionRollsNothingRare(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
		var chunk = level.getChunkAt(pos);
		long before = chunk.getInhabitedTime();
		chunk.setInhabitedTime(0);
		for (int i = 0; i < obujekuto.primordial.core.config.PrimordialConfig.get().danger().regionRareCap(); i++) {
			MobRarity.assign(helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1)), new MobData(Rarity.RARE, List.of()));
		}
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		for (int i = 0; i < 300; i++) {
			Rarity rarity = obujekuto.primordial.mob.Legendary.roll(zombie, level).rarity();
			helper.assertTrue(rarity.compareTo(Rarity.UNCOMMON) <= 0, Component.literal("rolled " + rarity));
		}
		chunk.setInhabitedTime(before);
		helper.succeed();
	}
}
