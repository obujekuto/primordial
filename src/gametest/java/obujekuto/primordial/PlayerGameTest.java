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
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.rarity.Rarity;

public class PlayerGameTest {
	@GameTest(maxTicks = 100)
	public void playersHaveVanillaHealth(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 40;
		helper.succeedWhen(() -> helper.assertValueEqual(player.getMaxHealth(), 20f, Component.literal("max health at level 40")));
	}

	@GameTest
	public void everyLevelCostsTheSame(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (int level : new int[] {0, 30, 60}) {
			player.setExperienceLevels(level);
			player.setExperiencePoints(0);
			player.giveExperiencePoints(125);
			helper.assertValueEqual(player.experienceLevel, level + 2, Component.literal("125 XP is two levels from " + level));
			helper.assertTrue(Math.abs(player.experienceProgress - 0.5f) < 0.001f, Component.literal("and half the bar, not " + player.experienceProgress));
		}
		helper.succeed();
	}

	@GameTest
	public void killXpScalesWithRarity(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setAttached(PrimordialData.MOB, new MobData(Rarity.RARE, List.of()));
		double fatigue = obujekuto.primordial.loot.KillRules.fatigueMultiplier(zombie);
		double mult = obujekuto.primordial.core.config.PrimordialConfig.get().rarity().rewardMult(Rarity.RARE);
		helper.assertValueEqual(MobRarity.scaleExperience(5, zombie), (int) Math.round(5 * mult * fatigue),
				Component.literal("5 × Rare reward × area fatigue, rounded"));
		helper.succeed();
	}
}
