package obujekuto.primordial;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.util.ProblemReporter;
import obujekuto.primordial.mob.MobModifiers;
import obujekuto.primordial.mixin.mob.MobAccessor;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.mob.MobAbilities;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.rarity.Rarity;

public class MobAbilityGameTest {
	@GameTest
	public void stunHoldsMobsAndPlayersBriefly(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		// a plain mob: a randomly rolled Unstoppable would make it immune
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of()));
		helper.assertTrue(Stun.apply(zombie) && Stun.stunned(zombie), Component.literal("mob stunned"));
		helper.assertFalse(Stun.apply(zombie), Component.literal("no chained mob stuns"));
		Zombie unstoppable = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 2, 1));
		MobRarity.assign(unstoppable, new MobData(Rarity.UNCOMMON, List.of("unstoppable")));
		helper.assertFalse(Stun.apply(unstoppable), Component.literal("Unstoppable mobs can't be stunned"));
		ServerPlayer player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel());
		helper.assertTrue(Stun.apply(player), Component.literal("player stunned"));
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, Component.literal("player can't move"));
		helper.assertFalse(Stun.apply(player), Component.literal("no stun again right away"));
		helper.succeed();
	}

	@GameTest
	public void wardingShieldsOthersNotItself(GameTestHelper helper) {
		var golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 3));
		Zombie warder = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(warder, new MobData(Rarity.RARE, List.of("warding")));
		Zombie ally = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 2, 1));
		MobRarity.assign(ally, new MobData(Rarity.COMMON, List.of()));
		warder.setTarget(golem);
		warder.tickCount = 0;
		MobAbilities.tick(warder);
		var resistance = ally.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
		helper.assertTrue(resistance != null && resistance.getAmplifier() == obujekuto.primordial.core.config.PrimordialConfig.get().combat().wardingAmplifier(),
				Component.literal("ally warded: " + resistance + ", target " + warder.getTarget()));
		helper.assertFalse(warder.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE), Component.literal("caster not warded"));
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void stormcallerBoltsHitOnlyTheTarget(GameTestHelper helper) {
		Zombie caster = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(caster, new MobData(Rarity.RARE, List.of("stormcaller", "stunning")));
		var target = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 2, 1));
		var bystander = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(4, 2, 1));
		caster.setTarget(target);
		float targetHealth = target.getHealth();
		float bystanderHealth = bystander.getHealth();
		MobAbilities.tick(caster);
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(target.getHealth() < targetHealth, Component.literal("target struck"));
			helper.assertValueEqual(bystander.getHealth(), bystanderHealth, Component.literal("bystander spared"));
			helper.assertFalse(Stun.stunned(target), Component.literal("a bolt doesn't stun"));
			helper.assertTrue(helper.getEntities(net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT).isEmpty(), Component.literal("no lightning entity"));
			helper.succeed();
		});
	}

	@GameTest
	public void grievousStopsHealingAboveHalf(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		player.snapTo(zombie.position());
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of("grievous")));
		MobAbilities.tick(zombie);
		player.setHealth(2);
		player.heal(100);
		helper.assertTrue(player.getHealth() <= player.getMaxHealth() / 2 + 1e-4, Component.literal("capped at half"));
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void etherealIgnoresFarAttackersForAWhile(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of("ethereal")));
		zombie.setNoAi(true);
		zombie.setHealth(zombie.getMaxHealth());
		zombie.setTarget(helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(7, 2, 7)));
		MobModifiers.tick(zombie);
		player.snapTo(zombie.position().add(8, 0, 0));
		float before = zombie.getHealth();
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 4);
		helper.assertTrue(zombie.getHealth() == before, Component.literal("no damage from 8 blocks"));
		player.snapTo(zombie.position().add(1, 0, 0));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 4);
		float close = zombie.getHealth();
		helper.assertTrue(close < before, Component.literal("damage up close"));
		var config = obujekuto.primordial.core.config.PrimordialConfig.get().combat();
		helper.runAfterDelay(Math.round(config.etherealSeconds() * 20) + 5, () -> {
			MobModifiers.tick(zombie);
			player.snapTo(zombie.position().add(8, 0, 0));
			zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 4);
			helper.assertTrue(zombie.getHealth() < close, Component.literal("damage from 8 blocks during the cooldown"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void bombardierFireballsNeverBurn(GameTestHelper helper) {
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
			}
		}
		Zombie owner = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(0, 2, 0));
		MobRarity.assign(owner, new MobData(Rarity.COMMON, List.of()));
		var target = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(1, 2, 1));
		target.setNoAi(true);
		MobRarity.assign(target, new MobData(Rarity.COMMON, List.of()));
		float before = target.getHealth();
		SmallFireball fireball = new SmallFireball(helper.getLevel(), owner, new Vec3(0, -1, 0));
		fireball.setPos(helper.absoluteVec(new Vec3(1.5, 5, 1.5)));
		fireball.addTag(MobAbilities.BOMBARD_TAG);
		helper.getLevel().addFreshEntity(fireball);
		SmallFireball miss = new SmallFireball(helper.getLevel(), owner, new Vec3(0, -1, 0));
		miss.setPos(helper.absoluteVec(new Vec3(2.5, 5, 0.5)));
		miss.addTag(MobAbilities.BOMBARD_TAG);
		helper.getLevel().addFreshEntity(miss);
		helper.succeedWhen(() -> {
			helper.assertTrue(fireball.isRemoved() && miss.isRemoved(), Component.literal("fireballs landed"));
			helper.assertTrue(target.getHealth() < before, Component.literal("target hurt"));
			helper.assertFalse(target.isOnFire(), Component.literal("target not burning"));
			helper.assertBlockNotPresent(Blocks.FIRE, new BlockPos(0, 2, 0), new BlockPos(2, 2, 2));
		});
	}

	@GameTest
	public void hailingSurvivesLosingItsTarget(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of("hailing")));
		var hailing = ((MobAccessor) zombie).primordial$goalSelector().getAvailableGoals().stream()
				.filter(goal -> goal.getGoal().getClass().getSimpleName().equals("HailingGoal")).findFirst().orElseThrow();
		hailing.start();
		zombie.setTarget(null);
		// longer than the slowest throw
		for (int i = 0; i < 200; i++) {
			hailing.tick();
		}
		helper.succeed();
	}

	@GameTest
	public void behavioursSurviveSaveAndLoad(GameTestHelper helper) {
		var level = helper.getLevel();
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of("leaping", "hailing")));
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		zombie.saveWithoutId(output);
		zombie.discard();
		Zombie loaded = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.LOAD);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
		level.addFreshEntity(loaded);
		List<String> goals = ((MobAccessor) loaded).primordial$goalSelector().getAvailableGoals().stream().map(goal -> goal.getGoal().getClass().getSimpleName()).toList();
		helper.assertTrue(goals.contains("LeapAtTargetGoal") && goals.contains("HailingGoal"), Component.literal("goals after loading: " + goals));
		helper.succeed();
	}

	@GameTest
	public void convertedMobsHaveFullHealth(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.LEGENDARY, List.of()));
		var husk = zombie.convertTo(EntityTypes.HUSK, ConversionParams.single(zombie, true, true), converted -> {
		});
		helper.assertTrue(husk.getMaxHealth() >= 600 && husk.getHealth() == husk.getMaxHealth(), Component.literal("health " + husk.getHealth() + "/" + husk.getMaxHealth()));
		helper.succeed();
	}

	@GameTest
	public void stunnedMobsDoNotBlink(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(0, 2, 0));
		MobRarity.assign(zombie, new MobData(Rarity.RARE, List.of("blinking", "shrouded")));
		zombie.setTarget(helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(7, 2, 7)));
		helper.assertTrue(Stun.apply(zombie), Component.literal("stunned"));
		Vec3 before = zombie.position();
		MobModifiers.tick(zombie);
		helper.assertTrue(zombie.position().equals(before) && !zombie.isInvisible(), Component.literal("no blink or shroud while stunned"));
		helper.succeed();
	}

	@GameTest
	public void volleyArrowsMatchTheOneFired(GameTestHelper helper) {
		var stray = helper.spawn(EntityTypes.STRAY, new BlockPos(1, 2, 1));
		MobRarity.assign(stray, new MobData(Rarity.RARE, List.of("volley")));
		stray.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		stray.performRangedAttack(helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 1)), 1);
		List<String> arrows = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, stray.getBoundingBox().inflate(4), arrow -> arrow.getOwner() == stray).stream().map(arrow -> {
			TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
			arrow.saveWithoutId(output);
			var tag = output.buildResult();
			return tag.get("damage") + " " + tag.get("item") + " " + tag.get("weapon");
		}).toList();
		helper.assertValueEqual(arrows.size(), 5, Component.literal("arrows"));
		helper.assertTrue(arrows.stream().distinct().count() == 1 && arrows.getFirst().contains("slowness"), Component.literal("arrows alike: " + arrows));
		helper.succeed();
	}

	/** A husk that only moves when an ability moves it, on a stone floor, with a target in the far corner. */
	private static net.minecraft.world.entity.monster.zombie.Husk fighter(GameTestHelper helper, String modifier) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
		var husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(1, 2, 1));
		MobRarity.assign(husk, new MobData(Rarity.UNCOMMON, List.of(modifier)));
		husk.setHealth(husk.getMaxHealth());
		husk.setTarget(helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 6)));
		return husk;
	}

	private static double value(String modifier) {
		return obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(modifier).value();
	}

	@GameTest
	public void berserkingGrowsAsHealthDrops(GameTestHelper helper) {
		var husk = fighter(helper, "berserking");
		var source = husk.damageSources().mobAttack(husk);
		double speed = husk.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		helper.assertValueEqual(MobModifiers.scaleDamage(10, husk.getTarget(), source), 10f, Component.literal("damage at full health"));
		husk.setHealth(husk.getMaxHealth() / 2);
		MobModifiers.tick(husk);
		helper.assertValueEqual(MobModifiers.scaleDamage(10, husk.getTarget(), source), (float) (10 * (1 + value("berserking") / 2)), Component.literal("damage at half health"));
		helper.assertTrue(husk.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > speed, Component.literal("faster"));
		helper.succeed();
	}

	@GameTest
	public void executingHurtsWeakPlayersMore(GameTestHelper helper) {
		var husk = fighter(helper, "executing");
		var source = husk.damageSources().mobAttack(husk);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertValueEqual(MobModifiers.scaleDamage(10, player, source), 10f, Component.literal("damage at full health"));
		player.setHealth(player.getMaxHealth() / 2 - 1);
		helper.assertValueEqual(MobModifiers.scaleDamage(10, player, source), (float) (10 * (1 + value("executing"))), Component.literal("damage below half health"));
		helper.succeed();
	}

	@GameTest
	public void marksHelpEveryMob(GameTestHelper helper) {
		var husk = fighter(helper, "marking");
		var target = husk.getTarget();
		helper.assertValueEqual(MobModifiers.scaleDamage(10, target, husk.damageSources().mobAttack(husk)), 10f, Component.literal("damage of the first hit"));
		target.hurtServer(helper.getLevel(), husk.damageSources().mobAttack(husk), 1);
		var other = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(3, 2, 1));
		MobRarity.assign(other, MobData.COMMON);
		helper.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), Component.literal("glows"));
		helper.assertValueEqual(MobModifiers.scaleDamage(10, target, other.damageSources().mobAttack(other)), (float) (10 * (1 + value("marking"))), Component.literal("damage from another mob"));
		helper.assertValueEqual(MobModifiers.scaleDamage(10, target, husk.damageSources().mobAttack(husk)), (float) (10 * (1 + value("marking"))), Component.literal("damage from the mob that marked"));
		helper.succeed();
	}

	@GameTest
	public void shieldbreakingDisablesShields(GameTestHelper helper) {
		helper.assertValueEqual(fighter(helper, "shieldbreaking").getSecondsToDisableBlocking(), (float) value("shieldbreaking"), Component.literal("seconds"));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void slammingLandsOnItsTarget(GameTestHelper helper) {
		var husk = fighter(helper, "slamming");
		var target = husk.getTarget();
		var bystander = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(6, 2, 5));
		double[] highest = {husk.getY()};
		helper.onEachTick(() -> highest[0] = Math.max(highest[0], husk.getY()));
		helper.runAfterDelay(10, () -> MobModifiers.tick(husk));
		helper.runAfterDelay(24, () -> helper.assertTrue(target.getHealth() == target.getMaxHealth(), Component.literal("no damage before it lands")));
		helper.runAfterDelay(45, () -> {
			helper.assertTrue(highest[0] > helper.absolutePos(BlockPos.ZERO).getY() + 6, Component.literal("leapt to " + highest[0]));
			helper.assertTrue(target.getHealth() < target.getMaxHealth(), Component.literal("target hit, husk at " + helper.relativeVec(husk.position())));
			helper.assertTrue(bystander.getHealth() == bystander.getMaxHealth(), Component.literal("bystander spared"));
			helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), Component.literal("no fall damage"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100)
	public void hookingPullsItsTargetClose(GameTestHelper helper) {
		var husk = fighter(helper, "hooking");
		helper.runAfterDelay(10, () -> MobModifiers.tick(husk));
		helper.runAfterDelay(50, () -> {
			float distance = husk.distanceTo(husk.getTarget());
			helper.assertTrue(distance > 0.5 && distance < 4, Component.literal("pulled to " + distance + " blocks"));
			helper.succeed();
		});
	}

	@GameTest
	public void howlingCallsIdleMonsters(GameTestHelper helper) {
		var husk = fighter(helper, "howling");
		var idle = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new BlockPos(5, 2, 1));
		// other tests' mobs are in reach too
		var all = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, husk.getBoundingBox().inflate(value("howling")), mob -> mob.getTarget() == null);
		MobModifiers.tick(husk);
		boolean called = idle.getTarget() == husk.getTarget();
		all.forEach(mob -> {
			if (mob.getTarget() == husk.getTarget()) {
				mob.setTarget(null);
			}
		});
		helper.assertTrue(called, Component.literal("the idle husk joins"));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void scorchingSetsPlayersOnFire(GameTestHelper helper) {
		var husk = fighter(helper, "scorching");
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.runAfterDelay(10, () -> {
			player.snapTo(husk.position());
			MobModifiers.tick(husk);
		});
		helper.runAfterDelay(22, () -> {
			helper.assertTrue(player.getRemainingFireTicks() > 0, Component.literal("on fire"));
			helper.assertTrue(helper.getBlockState(new BlockPos(1, 2, 1)).isAir(), Component.literal("no fire block"));
			helper.succeed();
		});
	}
}
