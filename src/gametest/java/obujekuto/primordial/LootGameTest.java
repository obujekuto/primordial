package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.rarity.Rarity;

public class LootGameTest {
	private static Zombie zombie(GameTestHelper helper, int level) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobLevels.assign(zombie, new MobData(level, Rarity.COMMON, List.of()));
		zombie.setHealth(zombie.getMaxHealth());
		return zombie;
	}

	private static ServerPlayer player(GameTestHelper helper, int level) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.experienceLevel = level;
		return player;
	}

	@GameTest
	public void killsNearbyTireTheArea(GameTestHelper helper) {
		Zombie probe = zombie(helper, 1);
		double before = KillRules.fatigueMultiplier(probe);
		for (int i = 0; i < 4; i++) {
			zombie(helper, 1).kill(helper.getLevel());
		}
		double perKill = PrimordialConfig.get().loot().fatiguePerKill();
		helper.assertTrue(KillRules.fatigueMultiplier(probe) <= before - 4 * perKill + 1e-9,
				Component.literal("multiplier " + before + " → " + KillRules.fatigueMultiplier(probe)));
		helper.succeed();
	}

	@GameTest
	public void dropsNeedAPlayerKillWithMostOfTheDamage(GameTestHelper helper) {
		ServerPlayer player = player(helper, 10);
		Zombie zombie = zombie(helper, 10);
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
		helper.assertTrue(KillRules.dropEarner(zombie, player.damageSources().playerAttack(player)) == player, Component.literal("player kill"));
		helper.assertTrue(null == KillRules.dropEarner(zombie, helper.getLevel().damageSources().fall()), Component.literal("fall kill"));

		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		Zombie shared = zombie(helper, 10);
		shared.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 6);
		shared.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertTrue(null == KillRules.dropEarner(shared, player.damageSources().playerAttack(player)), Component.literal("golem did most"));

		Zombie spawned = zombie(helper, 10);
		spawned.setAttached(PrimordialData.FROM_SPAWNER, true);
		spawned.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
		helper.assertTrue(null == KillRules.dropEarner(spawned, player.damageSources().playerAttack(player)), Component.literal("spawner mob"));

		player.experienceLevel = 60;
		helper.assertTrue(null == KillRules.dropEarner(zombie, player.damageSources().playerAttack(player)), Component.literal("gray mob"));
		helper.succeed();
	}
}
