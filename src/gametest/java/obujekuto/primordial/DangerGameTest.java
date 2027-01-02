package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.phys.AABB;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.core.data.Settling;
import obujekuto.primordial.hud.Sidebar;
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
		helper.assertValueEqual(Danger.at(level, pos), Danger.wild(level, pos), Component.literal("a fresh chunk is wild"));
		chunk.setInhabitedTime(5 * 72_000L);
		helper.assertTrue(Danger.at(level, pos) <= 0.5 * Danger.wild(level, pos) + 1e-9, Component.literal("five hours in, half settled: " + Danger.at(level, pos)));
		chunk.setInhabitedTime(100 * 72_000L);
		helper.assertValueEqual(Danger.at(level, pos), 0.0, Component.literal("settled"));
		chunk.setInhabitedTime(before);
		helper.assertTrue(Danger.inSpawnArea(level, level.getRespawnData().pos()), Component.literal("world spawn is in the spawn area"));
		helper.succeed();
	}

	@GameTest
	public void dangerRisesWithDistanceFromSpawn(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos spawn = level.getRespawnData().pos();
		// the safe area reaches 80 blocks; danger is 0.2 there and 1 at 2500 blocks
		for (var expected : java.util.Map.of(0, 0.0, 685, 0.4, 1290, 0.6, 2500, 1.0, 50_000, 1.0).entrySet()) {
			helper.assertTrue(Math.abs(Danger.wild(level, spawn.east(expected.getKey())) - expected.getValue()) < 1e-9,
					Component.literal(expected.getKey() + " blocks out: " + Danger.wild(level, spawn.east(expected.getKey()))));
		}
		var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
		BlockPos portal = new BlockPos((spawn.getX() + 1290) / 8, 64, spawn.getZ() / 8);
		helper.assertTrue(Math.abs(Danger.wild(nether, portal) - 0.6) < 0.015, Component.literal("a Nether block counts as 8: " + Danger.wild(nether, portal)));
		var end = level.getServer().getLevel(net.minecraft.world.level.Level.END);
		helper.assertValueEqual(Danger.wild(end, BlockPos.ZERO), 1.0, Component.literal("the End is wild everywhere"));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void regionalDifficultyFollowsDanger(GameTestHelper helper) {
		var level = helper.getLevel();
		BlockPos pos = level.getRespawnData().pos().east(20_000);
		helper.assertValueEqual(level.getCurrentDifficultyAt(pos).getEffectiveDifficulty(), Danger.difficulty(level, pos, 1).getEffectiveDifficulty(),
				Component.literal("an unloaded chunk counts as unsettled"));
		level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
		helper.startSequence().thenExecuteAfter(60, () -> {
			var chunk = level.getChunkAt(pos);
			chunk.setInhabitedTime(0);
			float wild = level.getCurrentDifficultyAt(pos).getEffectiveDifficulty();
			chunk.setInhabitedTime(5 * 72_000L);
			float half = level.getCurrentDifficultyAt(pos).getEffectiveDifficulty();
			chunk.setInhabitedTime(100 * 72_000L);
			float settled = level.getCurrentDifficultyAt(pos).getEffectiveDifficulty();
			helper.assertTrue(wild > half && half > settled, Component.literal("falls as the chunk settles: " + wild + ", " + half + ", " + settled));
			helper.assertValueEqual(settled, level.getDifficulty().getId() * 0.75f, Component.literal("settled land has vanilla's lowest"));
			helper.assertValueEqual(level.getCurrentDifficultyAt(level.getRespawnData().pos()).getEffectiveDifficulty(), settled, Component.literal("so does spawn"));
		}).thenExecute(() -> level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false)).thenSucceed();
	}

	@GameTest
	public void anAbandonedChunkTurnsWildAgain(GameTestHelper helper) {
		var level = helper.getLevel();
		var chunk = level.getChunkAt(helper.absolutePos(new BlockPos(1, 2, 1)));
		long hour = 72_000;
		long now = level.getGameTime();
		long lived = chunk.getInhabitedTime();
		// settled 10 h, then left alone
		for (var expected : java.util.Map.of(0, 10.0, 48, 5.0, 96, 0.0, 500, 0.0).entrySet()) {
			chunk.setAttached(PrimordialData.SETTLING, new Settling(10 * hour, lived, now - expected.getKey() * hour));
			helper.assertValueEqual(Danger.settledHours(level, chunk), expected.getValue(), Component.literal("after " + expected.getKey() + " empty hours"));
		}
		// 48 empty hours, then 2 with a player there
		chunk.setAttached(PrimordialData.SETTLING, new Settling(10 * hour, lived, now - 50 * hour));
		chunk.setInhabitedTime(lived + 2 * hour);
		helper.assertValueEqual(Danger.settledHours(level, chunk), 7.0, Component.literal("settles again from what was left"));
		// the record is renewed every ten minutes of play
		chunk.setInhabitedTime(3 * hour);
		chunk.setAttached(PrimordialData.SETTLING, new Settling(hour, 2 * hour, now - hour));
		Danger.inhabited(level, chunk);
		helper.assertValueEqual(chunk.getAttached(PrimordialData.SETTLING), new Settling(2 * hour, 3 * hour, now), Component.literal("recorded"));
		chunk.removeAttached(PrimordialData.SETTLING);
		chunk.setInhabitedTime(lived);
		helper.succeed();
	}

	@GameTest
	public void theSidebarTitleShowsDanger(GameTestHelper helper) {
		helper.assertValueEqual(Sidebar.dangerColor(0), 0x55FF55, Component.literal("safe is green"));
		helper.assertValueEqual(Sidebar.dangerColor(0.5), 0xFFFF55, Component.literal("halfway is yellow"));
		helper.assertValueEqual(Sidebar.dangerColor(1), 0xFF5555, Component.literal("wild is red"));
		helper.succeed();
	}

	@GameTest
	@SuppressWarnings("unchecked")
	public void theSidebarStartsWithDanger(GameTestHelper helper) throws ReflectiveOperationException {
		var player = helper.makeMockServerPlayerInLevel();
		BlockPos spawn = helper.getLevel().getRespawnData().pos();
		player.snapTo(spawn.getX(), spawn.getY(), spawn.getZ());
		Sidebar.setShown(player, true);
		var field = Sidebar.class.getDeclaredField("SENT");
		field.setAccessible(true);
		var sent = ((java.util.Map<java.util.UUID, java.util.Map<String, Sidebar.Entry>>) field.get(null)).get(player.getUUID());
		helper.assertValueEqual(sent.get("danger"), new Sidebar.Entry(Component.literal("Danger"), Component.literal("0%").withColor(0x55FF55)),
				Component.literal("Danger line at spawn"));
		helper.succeed();
	}

	/** Spawns a patrol of this size through vanilla's spawner. */
	private static List<PatrollingMonster> patrol(GameTestHelper helper, BlockPos pos, int size) {
		var level = helper.getLevel();
		try {
			var spawnMember = PatrolSpawner.class.getDeclaredMethod("spawnPatrolMember", ServerLevel.class, BlockPos.class, RandomSource.class, boolean.class);
			spawnMember.setAccessible(true);
			for (int i = 0; i < size; i++) {
				spawnMember.invoke(new PatrolSpawner(), level, pos, level.getRandom(), i == 0);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		var members = level.getEntitiesOfClass(PatrollingMonster.class, new AABB(pos).inflate(4));
		helper.assertTrue(members.stream().noneMatch(mob -> mob.getType() == EntityTypes.RAVAGER && !mob.isVehicle()), Component.literal("Ravagers are ridden"));
		members.forEach(net.minecraft.world.entity.Entity::discard);
		return members;
	}

	@GameTest(maxTicks = 1200)
	public void patrolsFollowDanger(GameTestHelper helper) {
		var level = helper.getLevel();
		// far enough from world spawn to be fully wild
		BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1)).offset(6000, 0, 0);
		level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(pos)), Component.literal("entities load a little after the chunk")))
				.thenExecute(() -> patrolsFollowDanger(helper, pos))
				.thenExecute(() -> level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false)).thenSucceed();
	}

	private static void patrolsFollowDanger(GameTestHelper helper, BlockPos pos) {
		var level = helper.getLevel();
		var chunk = level.getChunkAt(pos);
		level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
		chunk.setInhabitedTime(100 * 72_000L);
		float settled = level.getCurrentDifficultyAt(pos).getEffectiveDifficulty();
		var members = patrol(helper, pos, 5);
		helper.assertTrue(members.size() == 5 && members.stream().allMatch(mob -> mob.getType() == EntityTypes.PILLAGER),
				Component.literal("settled land gets Pillagers: " + members));

		chunk.setInhabitedTime(0);
		helper.assertTrue(level.getCurrentDifficultyAt(pos).getEffectiveDifficulty() > settled, Component.literal("bigger patrols in the wild"));
		var seen = new java.util.HashSet<net.minecraft.world.entity.EntityType<?>>();
		for (int i = 0; i < 100; i++) {
			members = patrol(helper, pos, 5);
			helper.assertValueEqual(members.size(), 5, Component.literal("members"));
			members.forEach(mob -> seen.add(mob.getType()));
			helper.assertTrue(members.stream().filter(mob -> mob.getType() == EntityTypes.RAVAGER).count() <= 1, Component.literal("one Ravager at most"));
			helper.assertTrue(members.stream().filter(mob -> mob.getType() == EntityTypes.EVOKER || mob.getType() == EntityTypes.ILLUSIONER).count() <= 1,
					Component.literal("one spellcaster at most"));
		}
		helper.assertTrue(seen.contains(EntityTypes.VINDICATOR) && seen.contains(EntityTypes.EVOKER) && seen.contains(EntityTypes.RAVAGER),
				Component.literal("other illagers in the wild: " + seen));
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
		helper.assertValueEqual(Math.round(zombie.getMaxHealth()), 600, Component.literal("Legendary health"));
		helper.succeed();
	}

	@GameTest
	public void raritiesHaveAMinimumHealth(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.UNCOMMON, List.of()));
		helper.assertValueEqual(zombie.getMaxHealth(), 30f, Component.literal("Uncommon"));
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of()));
		helper.assertValueEqual(Math.round(zombie.getMaxHealth()), 60, Component.literal("Rare"));
		MobRarity.assign(zombie, new MobData(Rarity.EPIC, List.of()));
		helper.assertValueEqual(Math.round(zombie.getMaxHealth()), 150, Component.literal("Epic"));
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of("hulking")));
		helper.assertValueEqual(Math.round(zombie.getMaxHealth()), 700, Component.literal("Legendary with Hulking"));
		var ravager = helper.spawn(EntityTypes.RAVAGER, new BlockPos(1, 2, 1));
		MobRarity.assign(ravager, new MobData(Rarity.EPIC, List.of()));
		helper.assertValueEqual(ravager.getMaxHealth(), 300f, Component.literal("an Epic Ravager is above the minimum"));
		var wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		MobRarity.assign(wolf, new MobData(Rarity.LEGENDARY, List.of()));
		helper.assertValueEqual(Math.round(wolf.getMaxHealth()), 600, Component.literal("wild wolf"));
		wolf.tame(helper.makeMockServerPlayerInLevel());
		helper.assertValueEqual(wolf.getMaxHealth(), 240f, Component.literal("tamed wolf"));
		helper.succeed();
	}

	@GameTest
	public void piecesOfASplitSlimeAreCommon(GameTestHelper helper) {
		var slime = helper.spawn(EntityTypes.SLIME, new BlockPos(1, 2, 1));
		slime.setSize(4, true);
		MobRarity.assign(slime, new MobData(Rarity.LEGENDARY, List.of()));
		helper.assertValueEqual(Math.round(slime.getMaxHealth()), 600, Component.literal("big slime"));
		slime.setHealth(0);
		slime.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
		var pieces = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, new AABB(slime.blockPosition()).inflate(3), piece -> piece != slime && piece.getSize() == 2);
		helper.assertFalse(pieces.isEmpty(), Component.literal("split"));
		for (var piece : pieces) {
			helper.assertValueEqual(piece.getAttached(PrimordialData.MOB).rarity(), Rarity.COMMON, Component.literal("piece's rarity"));
			helper.assertValueEqual(piece.getMaxHealth(), 4f, Component.literal("piece's health"));
			helper.assertFalse(piece.hasCustomName(), Component.literal("piece has a nameplate"));
			helper.assertFalse(piece.isPersistenceRequired(), Component.literal("piece never despawns"));
			piece.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void rarerMobsHitMoreEvenly(GameTestHelper helper) {
		var sources = helper.getLevel().damageSources();
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
		zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(3);
		var brute = helper.spawnWithNoFreeWill(EntityTypes.PIGLIN_BRUTE, new BlockPos(3, 2, 1));
		brute.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(13);
		var skeleton = helper.spawnWithNoFreeWill(EntityTypes.SKELETON, new BlockPos(1, 2, 3));
		var arrow = sources.arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(helper.getLevel(), skeleton, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null), skeleton);
		for (var mob : List.of(zombie, brute, skeleton)) {
			MobRarity.assign(mob, MobData.COMMON);
		}
		helper.assertValueEqual(MobRarity.scaleDamage(3, sources.mobAttack(zombie)), 3f, Component.literal("Common mobs keep their damage"));
		for (var mob : List.of(zombie, brute, skeleton)) {
			MobRarity.assign(mob, new MobData(Rarity.LEGENDARY, List.of()));
		}
		// base damage x (target / base) ^ 0.6 x 1.6
		helper.assertTrue(Math.abs(MobRarity.scaleDamage(3, sources.mobAttack(zombie)) - 6.52) < 0.01, Component.literal("Legendary zombie"));
		helper.assertTrue(Math.abs(MobRarity.scaleDamage(4, arrow) - 8.16) < 0.01, Component.literal("Legendary skeleton's arrow"));
		helper.assertTrue(Math.abs(MobRarity.scaleDamage(10, sources.explosion(zombie, zombie)) - 16) < 0.01, Component.literal("explosions only get the multiplier"));
		helper.assertTrue(Math.abs(MobRarity.scaleDamage(13, sources.mobAttack(brute)) - 13 * Math.pow(1.05, 4)) < 0.01, Component.literal("Legendary brute: four steps of 5%"));
		helper.succeed();
	}

	/** Vindicators and Piglin Brutes hit for 10 with their axes, 13 in vanilla, and each rarity 5% harder. */
	@GameTest
	public void vindicatorsAndBrutesHitForTheConfiguredDamage(GameTestHelper helper) {
		var danger = obujekuto.primordial.core.config.PrimordialConfig.get().danger();
		var vindicator = helper.spawnWithNoFreeWill(EntityTypes.VINDICATOR, new BlockPos(1, 2, 1));
		vindicator.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_AXE));
		var brute = helper.spawnWithNoFreeWill(EntityTypes.PIGLIN_BRUTE, new BlockPos(3, 2, 1));
		brute.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_AXE));
		helper.runAfterDelay(2, () -> {
			for (var mob : List.of(vindicator, brute)) {
				double expected = mob == vindicator ? danger.damageVindicator() : danger.damagePiglinBrute();
				double hit = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
				helper.assertTrue(Math.abs(hit - expected) < 1e-3, Component.literal(mob.getType() + " hits for " + hit));
				MobRarity.assign(mob, new MobData(Rarity.LEGENDARY, List.of()));
				float legendary = MobRarity.scaleDamage((float) hit, mob.damageSources().mobAttack(mob));
				helper.assertTrue(Math.abs(legendary - 10 * Math.pow(1.05, 4)) < 0.01, Component.literal("Legendary " + mob.getType() + " hits for " + legendary));
			}
			helper.succeed();
		});
	}

	/** Every mob with a damage target, with every kind of hit, and with a weapon that makes it much stronger. */
	@GameTest
	public void everyRarityHitsHarderThanTheOneBelow(GameTestHelper helper) {
		var level = helper.getLevel();
		var sources = level.damageSources();
		for (String id : obujekuto.primordial.core.config.PrimordialConfig.get().damageTargets().keySet()) {
			var mob = (net.minecraft.world.entity.Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(id))
					.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			var arrow = sources.arrow(new net.minecraft.world.entity.projectile.arrow.Arrow(level, mob, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null), mob);
			var attack = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
			for (double damage : new double[] {1, 6, 13, 30}) {
				if (attack != null) {
					attack.setBaseValue(damage);
				}
				for (var source : List.of(sources.mobAttack(mob), arrow, sources.explosion(mob, mob))) {
					float below = 0;
					for (Rarity rarity : Rarity.values()) {
						mob.setAttached(obujekuto.primordial.core.data.PrimordialData.MOB, new MobData(rarity, List.of()));
						float hit = MobRarity.scaleDamage(10, source);
						helper.assertTrue(hit >= below * 1.0499f, Component.literal(rarity + " " + id + " " + source.getMsgId() + " at " + damage + ": " + hit + " after " + below));
						below = hit;
					}
				}
			}
			mob.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void bossesAreLegendaryWithTheirOwnHealth(GameTestHelper helper) {
		for (String id : List.of("hardened", "arrowproof", "ethereal", "elusive", "armored", "shielded", "regenerating", "fireproof", "frostproof", "poisonproof", "witherproof", "healer", "warding")) {
			helper.assertTrue(java.util.Collections.disjoint(obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(id).mobs(), List.of("ender_dragon", "wither", "warden", "elder_guardian")),
					Component.literal(id + " only makes a boss fight longer"));
		}
		helper.assertFalse(obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get("howling").mobs().contains("ender_dragon"), Component.literal("no Howling among the End's endermen"));
		for (var expected : java.util.Map.of(EntityTypes.ENDER_DRAGON, 350f, EntityTypes.WITHER, 525f, EntityTypes.WARDEN, 875f).entrySet()) {
			var boss = (net.minecraft.world.entity.Mob) expected.getKey().create(helper.getLevel(), EntitySpawnReason.COMMAND);
			boss.setAttached(PrimordialData.MOB, MobData.COMMON);
			boss.setNoAi(true);
			boss.snapTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1, 2, 1)));
			helper.getLevel().addFreshEntity(boss);
			helper.assertValueEqual(boss.getMaxHealth(), expected.getValue(), Component.literal(boss.getType() + " max health"));
			helper.assertValueEqual(boss.getHealth(), expected.getValue(), Component.literal(boss.getType() + " starts at full health"));
			helper.assertFalse(obujekuto.primordial.mob.Stun.apply(boss), Component.literal(boss.getType() + " can't be stunned"));
			MobData data = boss.getAttached(PrimordialData.MOB);
			helper.assertValueEqual(data.rarity(), Rarity.LEGENDARY, Component.literal(boss.getType() + " rarity"));
			helper.assertTrue(data.name().isEmpty(), Component.literal(boss.getType() + " keeps its name"));
			helper.assertFalse(boss.isPersistenceRequired(), Component.literal(boss.getType() + " may leave"));
			helper.assertValueEqual(MobRarity.scaleDamage(10, boss.damageSources().mobAttack(boss)), 10f, Component.literal(boss.getType() + " damage"));
			boss.discard();
		}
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
