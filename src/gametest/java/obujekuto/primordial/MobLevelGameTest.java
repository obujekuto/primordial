package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.zombie.Zombie;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.rarity.Rarity;

public class MobLevelGameTest {
	@GameTest
	public void hostileMobGetsLevelHealthAndNameplate(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobData data = zombie.getAttached(PrimordialData.MOB);
		helper.assertTrue(data != null, Component.literal("zombie has a level"));
		int expected = data.level();
		helper.assertTrue(expected >= 1 && expected <= 80, Component.literal("level " + expected));

		double multiplier = obujekuto.primordial.level.LevelsConfig.growth(PrimordialConfig.get().levels().mobHealthPerLevel(), expected) + MobModifiers.value(zombie, "hulking");
		double base = zombie.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
		helper.assertTrue(Math.abs(zombie.getMaxHealth() - base * multiplier) < 0.01, Component.literal("max health " + zombie.getMaxHealth()));
		helper.assertValueEqual(zombie.getHealth(), zombie.getMaxHealth(), Component.literal("spawns at full health"));
		helper.assertTrue(zombie.getCustomName().getString().startsWith("Level " + expected + " Zombie"), Component.literal("nameplate " + zombie.getCustomName().getString()));
		helper.succeed();
	}

	@GameTest
	public void passiveMobGetsNoLevel(GameTestHelper helper) {
		Cow cow = helper.spawn(EntityTypes.COW, new BlockPos(1, 2, 1));
		helper.assertFalse(cow.hasAttached(PrimordialData.MOB), Component.literal("cow has no level"));
		helper.assertFalse(cow.hasCustomName(), Component.literal("cow has no nameplate"));
		helper.succeed();
	}

	@GameTest
	public void leveledAttackerDealsScaledDamage(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		MobLevels.assign(zombie, new MobData(zombie.getAttached(PrimordialData.MOB).level(), Rarity.COMMON, java.util.List.of()));
		MobLevels.assign(golem, new MobData(golem.getAttached(PrimordialData.MOB).level(), Rarity.COMMON, java.util.List.of()));
		int level = zombie.getAttached(PrimordialData.MOB).level();
		double multiplier = obujekuto.primordial.level.LevelsConfig.growth(PrimordialConfig.get().levels().mobDamagePerLevel(), level);

		float before = golem.getHealth();
		golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 2);

		helper.assertTrue(Math.abs(before - golem.getHealth() - 2 * multiplier) < 0.01,
				Component.literal("damage " + (before - golem.getHealth()) + ", expected " + 2 * multiplier));
		helper.succeed();
	}

	@GameTest
	public void conversionKeepsLevel(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		zombie.setAttached(PrimordialData.MOB, new MobData(33, Rarity.COMMON, java.util.List.of()));
		Drowned drowned = zombie.convertTo(EntityTypes.DROWNED, ConversionParams.single(zombie, true, false), d -> {
		});
		helper.assertValueEqual(drowned.getAttached(PrimordialData.MOB).level(), 33, Component.literal("drowned level"));
		helper.assertValueEqual(drowned.getCustomName().getString(), "Level 33 Drowned", Component.literal("drowned nameplate"));
		helper.succeed();
	}
}
