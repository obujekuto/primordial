package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.spider.Spider;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.pet.PetLevels;
import obujekuto.primordial.rarity.Rarity;

public class PetGameTest {
	@GameTest
	public void wolfKeepsLevelAndEarnsXpFromAnAssist(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		MobLevels.assign(wolf, new MobData(5, Rarity.COMMON, List.of()));
		wolf.tame(player);
		helper.assertValueEqual(wolf.getAttached(PrimordialData.MOB).level(), 5, Component.literal("keeps its level when tamed"));

		Spider spider = helper.spawn(EntityTypes.SPIDER, new BlockPos(3, 2, 1));
		MobLevels.assign(spider, new MobData(5, Rarity.COMMON, List.of()));
		spider.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(wolf), 1);
		spider.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000);
		helper.assertTrue(wolf.getAttached(PrimordialData.MOB).experience() > 0, Component.literal("XP from helping kill a spider"));
		helper.succeed();
	}

	@GameTest
	public void petsLevelUpLikePlayersAndShowIt(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		MobLevels.assign(wolf, new MobData(1, Rarity.COMMON, List.of()));
		wolf.tame(player);
		float health = wolf.getMaxHealth();
		PetLevels.addExperience(wolf, 9 + 11 + 3);
		MobData data = wolf.getAttached(PrimordialData.MOB);
		helper.assertValueEqual(data.level(), 3, Component.literal("9 XP to level 2, 11 to level 3"));
		helper.assertValueEqual(data.experience(), 3, Component.literal("leftover XP"));
		helper.assertTrue(wolf.getMaxHealth() > health, Component.literal("more health"));
		helper.assertTrue(wolf.getCustomName().getString().startsWith("Level 3 "), Component.literal("level in its name"));
		PetLevels.addExperience(wolf, 1_000_000);
		helper.assertValueEqual(wolf.getAttached(PrimordialData.MOB).level(), 80, Component.literal("stops at 80"));
		helper.succeed();
	}

	@GameTest
	public void namedWolvesKeepTheirLevelInTheName(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Wolf wolf = helper.spawn(EntityTypes.WOLF, new BlockPos(1, 2, 1));
		MobLevels.assign(wolf, new MobData(7, Rarity.COMMON, List.of()));
		wolf.tame(player);
		wolf.setCustomName(Component.literal("Rex"));
		helper.assertValueEqual(wolf.getCustomName().getString(), "Level 7 Rex", Component.literal("named"));
		PetLevels.addExperience(wolf, 1_000);
		helper.assertTrue(wolf.getCustomName().getString().endsWith(" Rex") && !wolf.getCustomName().getString().equals("Level 7 Rex"),
				Component.literal("level up keeps the name: " + wolf.getCustomName().getString()));

		Cat cat = helper.spawn(EntityTypes.CAT, new BlockPos(3, 2, 1));
		cat.tame(player);
		helper.assertFalse(cat.hasAttached(PrimordialData.MOB), Component.literal("cats don't level"));
		helper.succeed();
	}
}
