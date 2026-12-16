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
import obujekuto.primordial.level.LevelDifference;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.rarity.Rarity;

public class LevelGapGameTest {
	@GameTest
	public void mobsAboveYouHitHarderAndTakeLess(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.experienceLevel = 20;
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobLevels.assign(zombie, new MobData(25, Rarity.COMMON, List.of()));
		var sources = helper.getLevel().damageSources();
		helper.assertTrue(Math.abs(LevelDifference.gap(10, player, sources.mobAttack(zombie)) - 12) < 1e-4, Component.literal("5 levels above: +20% damage"));
		helper.assertTrue(Math.abs(LevelDifference.gap(10, zombie, sources.playerAttack(player)) - 8) < 1e-4, Component.literal("5 levels above: -20% taken"));
		MobLevels.assign(zombie, new MobData(60, Rarity.COMMON, List.of()));
		helper.assertTrue(Math.abs(LevelDifference.gap(10, player, sources.mobAttack(zombie)) - 14) < 1e-4, Component.literal("capped at +40%"));
		MobLevels.assign(zombie, new MobData(10, Rarity.COMMON, List.of()));
		helper.assertTrue(LevelDifference.gap(10, player, sources.mobAttack(zombie)) == 10, Component.literal("no change below you"));
		helper.succeed();
	}
}
