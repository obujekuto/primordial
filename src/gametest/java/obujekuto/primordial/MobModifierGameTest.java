package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

public class MobModifierGameTest {
	private static Zombie zombie(GameTestHelper helper, Rarity rarity, ModifierRoll... rolls) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(rarity, List.of(rolls)));
		zombie.setHealth(zombie.getMaxHealth());
		return zombie;
	}

	private static IronGolem golem(GameTestHelper helper) {
		IronGolem golem = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		MobRarity.assign(golem, new MobData(Rarity.COMMON, List.of()));
		golem.setHealth(golem.getMaxHealth());
		return golem;
	}

	@GameTest
	public void nameplateListsModifiersInWhite(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.RARE, new ModifierRoll("hasted", 0.3), new ModifierRoll("vampiric", 0.4));
		helper.assertValueEqual(zombie.getCustomName().getString(), "Hasted Vampiric Zombie", Component.literal("nameplate"));
		Zombie ranked = zombie(helper, Rarity.RARE, new ModifierRoll("fiery", 0.7, 10), new ModifierRoll("ethereal", 10, 3));
		helper.assertValueEqual(ranked.getCustomName().getString(), "Fiery X Ethereal III Zombie", Component.literal("ranks in the name"));
		MobRarity.assign(ranked, new MobData(Rarity.UNCOMMON, List.of(new ModifierRoll("fiery", 0.7, 10))));
		helper.assertValueEqual(ranked.getCustomName().getString(), "Fiery X Zombie", Component.literal("Uncommon has a nameplate too"));
		MobRarity.assign(zombie, MobData.COMMON);
		helper.assertFalse(zombie.hasCustomName(), Component.literal("Common has no nameplate"));
		helper.succeed();
	}

	@GameTest
	public void attributesApplyAndReplace(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("armored", 6), new ModifierRoll("hulking", 1), new ModifierRoll("shielded", 0.25, 10));
		double baseArmor = zombie.getAttribute(Attributes.ARMOR).getBaseValue();
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), baseArmor + 6, Component.literal("armor"));
		helper.assertValueEqual(zombie.getMaxHealth(), 40f, Component.literal("hulking doubles health"));
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.SCALE), 1.5, Component.literal("hulking scale"));
		helper.assertValueEqual(zombie.getAbsorptionAmount(), 10f, Component.literal("shield is 25% of max health"));

		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of()));
		helper.assertValueEqual(zombie.getAttributeValue(Attributes.ARMOR), baseArmor, Component.literal("armor removed"));
		helper.assertValueEqual(zombie.getMaxHealth(), 20f, Component.literal("health back"));
		helper.assertValueEqual(zombie.getAbsorptionAmount(), 0f, Component.literal("shield removed"));
		helper.succeed();
	}

	@GameTest
	public void onHitEffectsAndBrutal(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("brutal", 0.5), new ModifierRoll("venomous", 0.5),
				new ModifierRoll("vampiric", 0.5));
		zombie.setHealth(5);
		IronGolem golem = golem(helper);
		float before = golem.getHealth();
		golem.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 2);
		// brutal makes the hit 3, then venomous follows with a poison hit of half that and 4 s of Poison
		helper.assertValueEqual(before - golem.getHealth(), 4.5f, Component.literal("brutal damage"));
		helper.assertTrue(golem.hasEffect(MobEffects.POISON), Component.literal("poisoned"));
		helper.assertValueEqual(golem.getEffect(MobEffects.POISON).getDuration(), 80, Component.literal("poison ticks"));
		helper.assertValueEqual(zombie.getHealth(), 6.5f, Component.literal("vampiric heal, half of the physical hit"));
		helper.succeed();
	}

	@GameTest
	public void innateMobsAlwaysCarryTheirElement(GameTestHelper helper) {
		var bogged = helper.spawnWithNoFreeWill(EntityTypes.BOGGED, new BlockPos(1, 2, 1));
		for (int i = 0; i < 20; i++) {
			MobRarity.assign(bogged, MobModifiers.roll(bogged, 1, 1, false));
			helper.assertValueEqual(MobModifiers.mainElement(bogged), "venomous", Component.literal("bogged main element"));
		}
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(3, 2, 1));
		int physical = 0;
		for (int i = 0; i < 400; i++) {
			MobRarity.assign(zombie, MobModifiers.roll(zombie, 1, Rarity.UNCOMMON));
			physical += MobModifiers.mainElement(zombie) == null ? 1 : 0;
		}
		helper.assertTrue(physical > 200 && physical < 280, Component.literal(physical + " of 400 Uncommon zombies hit physically, about 60% expected"));
		for (int i = 0; i < 100; i++) {
			MobRarity.assign(zombie, MobModifiers.roll(zombie, 1, 1, false));
			var data = zombie.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB);
			helper.assertTrue(data.rarity().compareTo(Rarity.forCount(data.modifiers().size())) <= 0, Component.literal("an element never raises rarity"));
		}
		for (int i = 0; i < 100; i++) {
			MobData common = MobModifiers.roll(zombie, 1, Rarity.COMMON);
			helper.assertTrue(common.modifiers().isEmpty(), Component.literal("no element on a Common zombie: " + common.modifiers()));
		}
		helper.assertFalse(MobModifiers.nameplate(bogged, bogged.getAttached(obujekuto.primordial.core.data.PrimordialData.MOB)).getString().contains("Venomous"),
				Component.literal("innate element left out of the name"));
		helper.succeed();
	}

	@GameTest
	public void thornedReflectsMelee(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("thorned", 0.5));
		Zombie attacker = zombie(helper, Rarity.COMMON);
		attacker.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3)));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 4);
		helper.assertTrue(attacker.getHealth() < 20, Component.literal("attacker took damage back"));
		helper.succeed();
	}

	@GameTest
	public void thornedReflectionIsCappedAndUnscaled(GameTestHelper helper) {
		Zombie thorned = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(thorned, new MobData(Rarity.RARE, List.of(new ModifierRoll("thorned", 10), new ModifierRoll("brutal", 1))));
		Zombie attacker = zombie(helper, Rarity.COMMON);
		attacker.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3)));
		float max = attacker.getMaxHealth();
		thorned.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(attacker), 4);
		double cap = obujekuto.primordial.core.config.PrimordialConfig.get().combat().thornedMaxFraction();
		helper.assertTrue(max - attacker.getHealth() <= max * cap + 1e-3, Component.literal("took " + (max - attacker.getHealth()) + " of " + max));
		helper.succeed();
	}

	@GameTest
	public void fieryMobsHalveFire(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("fiery", 4));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 4);
		// half of 4, then the zombie's own armor takes a little more off
		helper.assertTrue(zombie.getHealth() >= 18 && zombie.getHealth() < 18.2, Component.literal("half fire damage: " + zombie.getHealth()));
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(3, 2, 3));
		pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1);
		helper.assertTrue(pig.getRemainingFireTicks() > 0, Component.literal("pig ignited"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void regeneratingHealsEachSecond(GameTestHelper helper) {
		Spider spider = helper.spawn(EntityTypes.SPIDER, new BlockPos(1, 2, 1));
		MobRarity.assign(spider, new MobData(Rarity.UNCOMMON, List.of(new ModifierRoll("regenerating", 1))));
		spider.setHealth(10);
		helper.runAfterDelay(41, () -> {
			helper.assertTrue(spider.getHealth() >= 12, Component.literal("health " + spider.getHealth()));
			helper.succeed();
		});
	}

	@GameTest
	public void rolledRarityMatchesModifierCount(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		for (Rarity rarity : Rarity.values()) {
			MobData data = MobModifiers.roll(zombie, 40, rarity);
			helper.assertTrue(data.rarity() == rarity,
					Component.literal("zombie has enough modifiers for " + rarity + ", got " + data.rarity()));
			helper.assertValueEqual(data.modifiers().stream().map(ModifierRoll::id).distinct().count(), (long) data.modifiers().size(),
					Component.literal("no repeats"));
		}
		Pig pig = helper.spawn(EntityTypes.PIG, new BlockPos(3, 2, 3));
		helper.assertFalse(pig.hasAttached(PrimordialData.MOB), Component.literal("pig unleveled"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void volatileExplodesOnDeath(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("volatile", 1));
		Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(2, 2, 1));
		// let both land first, so the blast happens where the pig stands
		helper.runAfterDelay(10, () -> {
			zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel())), 1000);
			helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), Component.literal("the blast waits for its fuse"));
			helper.runAfterDelay(25, () -> {
				helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), Component.literal("pig hurt by the blast"));
				helper.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, new BlockPos(1, 2, 1));
				helper.succeed();
			});
		});
	}

	@GameTest
	public void summonerCallsCopiesBelowHalfHealth(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("summoner", 2));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 12);
		helper.assertTrue(zombie.getAttached(PrimordialData.MOB).summoned(), Component.literal("marked as summoned"));
		var zombies = helper.getLevel().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(5));
		helper.assertValueEqual(zombies.size(), 3, Component.literal("zombie and two copies"));
		helper.succeed();
	}

	@GameTest
	public void chargedCreeperIsAVanillaChargedCreeper(GameTestHelper helper) {
		Creeper creeper = helper.spawn(EntityTypes.CREEPER, new BlockPos(1, 2, 1));
		MobRarity.assign(creeper, new MobData(Rarity.UNCOMMON, List.of(new ModifierRoll("charged", 3, 10))));
		helper.assertTrue(creeper.isPowered(), Component.literal("Charged X"));
		Creeper weaker = helper.spawn(EntityTypes.CREEPER, new BlockPos(3, 2, 1));
		// its own roll at spawn may have been Charged X
		weaker.getEntityData().set(obujekuto.primordial.mixin.mob.CreeperAccessor.primordial$poweredData(), false);
		MobRarity.assign(weaker, new MobData(Rarity.UNCOMMON, List.of(new ModifierRoll("charged", 1.5, 5))));
		helper.assertFalse(weaker.isPowered(), Component.literal("Charged V adds blast power instead"));
		helper.succeed();
	}

	@GameTest
	public void vanillaEffectModifiersStay(GameTestHelper helper) {
		Zombie zombie = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("oozing", 0), new ModifierRoll("weaving", 0));
		helper.assertTrue(zombie.hasEffect(net.minecraft.world.effect.MobEffects.OOZING) && zombie.hasEffect(net.minecraft.world.effect.MobEffects.WEAVING),
				Component.literal("Oozing and Weaving"));
		helper.assertTrue(zombie.getEffect(net.minecraft.world.effect.MobEffects.OOZING).isInfiniteDuration(), Component.literal("for good"));
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of()));
		helper.assertTrue(!zombie.hasEffect(net.minecraft.world.effect.MobEffects.OOZING), Component.literal("gone with the modifier"));
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void onDeathModifiersNeedAPlayerKill(GameTestHelper helper) {
		var level = helper.getLevel();
		var area = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(16);
		Zombie burnt = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("oozing", 1, 10));
		burnt.hurtServer(level, level.damageSources().onFire(), 1000);
		// the effect goes off when the body is removed, a second after death
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, area).isEmpty(),
					Component.literal("no slimes after burning to death"));
			Zombie slain = zombie(helper, Rarity.UNCOMMON, new ModifierRoll("oozing", 1, 10));
			slain.hurtServer(level, level.damageSources().playerAttack(net.fabricmc.fabric.api.entity.FakePlayer.get(level)), 1000);
			helper.runAfterDelay(30, () -> {
				helper.assertFalse(level.getEntitiesOfClass(net.minecraft.world.entity.monster.cubemob.Slime.class, area).isEmpty(),
						Component.literal("slimes after a player kill"));
				helper.succeed();
			});
		});
	}
}
