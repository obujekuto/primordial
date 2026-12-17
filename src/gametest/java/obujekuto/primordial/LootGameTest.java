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
import net.minecraft.world.item.Items;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.loot.KillRules;
import obujekuto.primordial.rarity.Rarity;

public class LootGameTest {
	private static Zombie zombie(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, MobData.COMMON);
		zombie.setHealth(zombie.getMaxHealth());
		return zombie;
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	@GameTest
	public void playerKillsNearbyTireTheArea(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie probe = zombie(helper);
		double before = KillRules.fatigueMultiplier(probe);
		for (int i = 0; i < 4; i++) {
			zombie(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		}
		double perKill = PrimordialConfig.get().loot().fatiguePerKill();
		helper.assertTrue(KillRules.fatigueMultiplier(probe) <= before - 4 * perKill + 1e-9,
				Component.literal("multiplier " + before + " → " + KillRules.fatigueMultiplier(probe)));
		helper.succeed();
	}

	@GameTest
	public void otherDeathsDontTireTheArea(GameTestHelper helper) {
		Zombie probe = zombie(helper);
		double before = KillRules.fatigueMultiplier(probe);
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		for (int i = 0; i < 4; i++) {
			zombie(helper).kill(helper.getLevel());
			zombie(helper).hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 1000);
		}
		helper.assertTrue(KillRules.fatigueMultiplier(probe) >= before - 1e-9,
				Component.literal("multiplier " + before + " → " + KillRules.fatigueMultiplier(probe)));
		helper.succeed();
	}

	@GameTest
	public void dropsNeedAPlayerKillWithMostOfTheDamage(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = zombie(helper);
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
		helper.assertTrue(KillRules.dropEarners(zombie, player.damageSources().playerAttack(player)).equals(List.of(player)), Component.literal("player kill"));
		helper.assertTrue(KillRules.dropEarners(zombie, helper.getLevel().damageSources().fall()).isEmpty(), Component.literal("fall kill"));

		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		Zombie shared = zombie(helper);
		shared.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 6);
		shared.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertTrue(KillRules.dropEarners(shared, player.damageSources().playerAttack(player)).isEmpty(), Component.literal("golem did most"));

		Zombie spawned = zombie(helper);
		spawned.setAttached(PrimordialData.FROM_SPAWNER, true);
		spawned.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
		helper.assertTrue(KillRules.dropEarners(spawned, player.damageSources().playerAttack(player)).isEmpty(), Component.literal("spawner mob"));

		helper.succeed();
	}

	@GameTest
	public void legendaryMobsAlwaysDropTreasure(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = zombie(helper);
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of()));
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			var books = helper.getEntities(EntityTypes.ITEM).stream().map(item -> item.getItem()).filter(stack -> stack.is(Items.ENCHANTED_BOOK)).toList();
			helper.assertValueEqual(books.size(), 1, Component.literal("a Legendary always drops a book"));
			int maxRank = PrimordialConfig.get().enchanting().maxRank();
			helper.assertTrue(books.getFirst().get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS).entrySet().stream()
					.anyMatch(entry -> entry.getIntValue() == maxRank), Component.literal("with a rank X enchantment"));
			helper.succeed();
		});
	}

	@GameTest
	public void commonMobsDropNoTreasure(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		zombie(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 100000);
		helper.runAfterDelay(1, () -> {
			helper.assertTrue(helper.getEntities(EntityTypes.ITEM).stream().noneMatch(item -> item.getItem().is(Items.ENCHANTED_BOOK)),
					Component.literal("no book"));
			helper.succeed();
		});
	}

	@GameTest
	public void overkillDoesNotOutweighOthersDamage(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		Zombie zombie = zombie(helper);
		float health = zombie.getHealth();
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), health * 0.75f);
		zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		helper.assertTrue(KillRules.dropEarners(zombie, player.damageSources().playerAttack(player)).isEmpty(),
				Component.literal("a 1000 damage finishing blow counts as the quarter it took"));
		helper.succeed();
	}

	@GameTest
	public void everyHelperGetsKillXpAndADropRoll(GameTestHelper helper) {
		ServerPlayer first = player(helper);
		ServerPlayer second = player(helper);
		second.setUUID(java.util.UUID.randomUUID()); // mock players share one
		Zombie zombie = zombie(helper);
		zombie.hurtServer(helper.getLevel(), first.damageSources().playerAttack(first), 2);
		// within the hurt cooldown only damage above the last hit lands
		zombie.hurtServer(helper.getLevel(), second.damageSources().playerAttack(second), 3);
		helper.assertValueEqual(KillRules.dropEarners(zombie, second.damageSources().playerAttack(second)).size(), 2, Component.literal("earners"));
		zombie.hurtServer(helper.getLevel(), second.damageSources().playerAttack(second), 1000);
		helper.assertTrue(first.totalExperience > 0 && second.totalExperience > 0,
				Component.literal("both got XP: " + first.totalExperience + ", " + second.totalExperience));
		helper.assertTrue(helper.getEntities(EntityTypes.EXPERIENCE_ORB).isEmpty(), Component.literal("no orbs to grab"));
		helper.succeed();
	}
}
