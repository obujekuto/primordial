package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.rarity.Rarity;

public class PlayerGameTest {
	@GameTest(maxTicks = 100)
	public void maxHealthFollowsLevel(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 40;
		helper.succeedWhen(() -> helper.assertValueEqual(player.getMaxHealth(), 24f, Component.literal("max health at level 40")));
	}

	@GameTest
	public void xpCurveIsFlatterAfter30(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 30;
		player.experienceProgress = 0;
		player.giveExperiencePoints(123);
		helper.assertValueEqual(player.experienceLevel, 30, Component.literal("123 XP isn't enough at 30"));
		player.giveExperiencePoints(1);
		helper.assertValueEqual(player.experienceLevel, 31, Component.literal("124 XP reaches 31"));
		helper.succeed();
	}

	@GameTest
	public void killXpScalesWithLevelAndDifference(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setAttached(PrimordialData.MOB, new MobData(41, Rarity.COMMON, List.of()));
		player.experienceLevel = 40;
		double fatigue = obujekuto.primordial.loot.KillRules.fatigueMultiplier(zombie);
		helper.assertValueEqual(MobLevels.scaleExperience(5, zombie, player), (int) Math.round(5 * 1.8 * 1.05 * fatigue),
				Component.literal("5 × 1.8 × 1.05 × area fatigue, rounded"));
		player.experienceLevel = 60;
		helper.assertValueEqual(MobLevels.scaleExperience(5, zombie, player), 0, Component.literal("gray mob"));
		helper.succeed();
	}

	@GameTest
	public void woundedPlayersDontRegenerate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setHealth(4);
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWoundedTicks(100));
		player.healNaturally(1);
		helper.assertValueEqual(player.getHealth(), 4f, Component.literal("no regeneration while Wounded"));
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWoundedTicks(0));
		player.healNaturally(1);
		helper.assertValueEqual(player.getHealth(), 5f, Component.literal("regeneration after Wounded"));
		helper.succeed();
	}
}
