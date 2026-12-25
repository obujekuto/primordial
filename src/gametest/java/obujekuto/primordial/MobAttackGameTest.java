package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.mob.MobAbilities;
import obujekuto.primordial.mob.MobAttacks;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

/** The modifiers that borrow vanilla attacks. */
public class MobAttackGameTest {
	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static <T extends Mob> T plain(GameTestHelper helper, EntityType<T> type, int x, int z) {
		T mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, z));
		MobRarity.assign(mob, new MobData(Rarity.COMMON, List.of()));
		mob.setHealth(mob.getMaxHealth());
		return mob;
	}

	/** A Legendary Brutal zombie with one attack, aimed at the target. */
	private static Zombie caster(GameTestHelper helper, String modifier, double value, LivingEntity target) {
		Zombie zombie = plain(helper, EntityTypes.ZOMBIE, 1, 1);
		MobRarity.assign(zombie, new MobData(Rarity.EPIC, List.of(new ModifierRoll(modifier, value, 10), new ModifierRoll("brutal", 1), new ModifierRoll("stunning", 1))));
		zombie.setTarget(target);
		return zombie;
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	@GameTest(maxTicks = 60)
	public void stunnedMobsStandStillAndDontRoar(GameTestHelper helper) {
		floor(helper);
		var ravager = helper.spawn(EntityTypes.RAVAGER, new BlockPos(2, 2, 2));
		MobRarity.assign(ravager, new MobData(Rarity.COMMON, List.of()));
		var golem = plain(helper, EntityTypes.IRON_GOLEM, 5, 5);
		ravager.setTarget(golem);
		helper.runAfterDelay(2, () -> {
			check(helper, Stun.apply(ravager), "stunned");
			Vec3 at = ravager.position();
			helper.runAfterDelay(15, () -> {
				check(helper, Stun.stunned(ravager), "still stunned");
				check(helper, ravager.position().subtract(at).horizontalDistance() < 0.5, "stands still");
				check(helper, golem.getHealth() == golem.getMaxHealth(), "nobody hurt");
			});
			helper.runAfterDelay(22, () -> {
				check(helper, !Stun.stunned(ravager) && ravager.getRoarTick() == 0 && ravager.getStunnedTick() == 0, "over, without a roar");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 80)
	public void fangsHurtOnlyTheTargetByAFixedAmount(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 5, 1);
		var bystander = plain(helper, EntityTypes.PIG, 3, 1);
		Zombie zombie = caster(helper, "fanged", 6, target);
		MobAbilities.tick(zombie);
		helper.assertEntityPresent(EntityTypes.EVOKER_FANGS);
		helper.runAfterDelay(40, () -> {
			check(helper, Math.abs(target.getMaxHealth() - target.getHealth() - 6) < 0.01, "6 damage, took " + (target.getMaxHealth() - target.getHealth()));
			check(helper, !Stun.stunned(target), "fangs don't stun");
			check(helper, bystander.getHealth() == bystander.getMaxHealth(), "bystander spared");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void boomHitsInTheOpen(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 5, 1);
		Zombie zombie = caster(helper, "booming", 8, target);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(20, () -> check(helper, target.getHealth() == target.getMaxHealth(), "charges first"));
		helper.runAfterDelay(40, () -> {
			check(helper, Math.abs(target.getMaxHealth() - target.getHealth() - 8) < 0.01, "8 damage, took " + (target.getMaxHealth() - target.getHealth()));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void boomStopsAtAWall(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 5, 1);
		Zombie zombie = caster(helper, "booming", 8, target);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(10, () -> {
			for (int y = 2; y < 7; y++) {
				for (int z = 0; z < 5; z++) {
					helper.setBlock(new BlockPos(3, y, z), Blocks.STONE);
				}
			}
		});
		helper.runAfterDelay(45, () -> {
			check(helper, target.getHealth() == target.getMaxHealth(), "the wall stops it");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40)
	public void calledVexesGiveNothing(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 5, 5);
		Zombie zombie = caster(helper, "vexing", 30, target);
		MobAbilities.tick(zombie);
		List<Vex> vexes = helper.getLevel().getEntitiesOfClass(Vex.class, zombie.getBoundingBox().inflate(6));
		helper.assertValueEqual(vexes.size(), 2, Component.literal("vexes"));
		var player = helper.makeMockServerPlayerInLevel();
		vexes.forEach(vex -> {
			check(helper, MobAttacks.isSummon(vex), "marked");
			vex.setLastHurtByPlayer(player, 100);
			vex.kill(helper.getLevel());
		});
		helper.runAfterDelay(5, () -> {
			helper.assertEntityNotPresent(EntityTypes.ITEM);
			check(helper, helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, zombie.getBoundingBox().inflate(8)).isEmpty(), "no XP");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void decoysBurstAndNeverHurt(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 6);
		Zombie zombie = caster(helper, "illusory", 2, target);
		MobAbilities.tick(zombie);
		List<Zombie> decoys = helper.getLevel().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(8), MobAttacks::isDecoy);
		helper.assertValueEqual(decoys.size(), 3, Component.literal("decoys"));
		check(helper, !MobAttacks.isDecoy(zombie), "the mob itself is real");
		Zombie first = decoys.getFirst();
		check(helper, first.getCustomName().equals(zombie.getCustomName()), "same nameplate");
		check(helper, !first.shouldBeSaved() && zombie.shouldBeSaved(), "only the mob is saved");
		first.doHurtTarget(helper.getLevel(), target);
		check(helper, target.getHealth() == target.getMaxHealth(), "a decoy's hit does nothing");
		first.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(target), 1);
		check(helper, first.isRemoved(), "bursts when hit");
		helper.runAfterDelay(50, () -> {
			check(helper, decoys.stream().allMatch(Mob::isRemoved), "gone after their time");
			check(helper, zombie.isAlive(), "the mob stays");
			helper.assertEntityNotPresent(EntityTypes.ITEM);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void homingBulletLiftsForItsRank(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 5, 4);
		Zombie zombie = caster(helper, "homing", 3, target);
		MobAbilities.tick(zombie);
		helper.assertEntityPresent(EntityTypes.SHULKER_BULLET);
		helper.succeedWhen(() -> {
			var levitation = target.getEffect(MobEffects.LEVITATION);
			check(helper, levitation != null && levitation.getDuration() <= 60, "3 seconds of Levitation");
		});
	}

	@GameTest(maxTicks = 100)
	public void draconicCloudHurtsOnlyTheTarget(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 1);
		var bystander = plain(helper, EntityTypes.PIG, 6, 2);
		Zombie zombie = caster(helper, "draconic", 3, target);
		MobAbilities.tick(zombie);
		helper.succeedWhen(() -> {
			check(helper, !helper.getLevel().getEntitiesOfClass(AreaEffectCloud.class, target.getBoundingBox().inflate(4)).isEmpty(), "a cloud");
			check(helper, target.getHealth() < target.getMaxHealth() && target.getMaxHealth() - target.getHealth() < 10, "target hurt a little");
			check(helper, bystander.getHealth() == bystander.getMaxHealth(), "bystander spared");
		});
	}

	@GameTest(maxTicks = 100)
	public void brewingThrowsAPotion(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 5, 1);
		Zombie zombie = caster(helper, "brewing", 20, target);
		MobAbilities.tick(zombie);
		helper.succeedWhen(() -> check(helper, target.hasEffect(MobEffects.POISON), "poisoned"));
	}

	@GameTest(maxTicks = 100)
	public void windChargeThrowsTheTarget(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 5, 1);
		target.setNoAi(false);
		Zombie zombie = caster(helper, "gusting", 6, target);
		double y = target.getY();
		MobAbilities.tick(zombie);
		helper.succeedWhen(() -> check(helper, target.getY() > y + 0.3 || target.getX() > helper.absoluteVec(new Vec3(7, 2, 1)).x, "thrown"));
	}

	@GameTest(maxTicks = 100)
	public void rammingChargesAfterAWarning(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 6, 1);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of(new ModifierRoll("ramming", 1, 3))));
		helper.runAfterDelay(5, () -> {
			zombie.setTarget(target);
			MobAbilities.tick(zombie);
		});
		helper.runAfterDelay(20, () -> check(helper, target.getHealth() == target.getMaxHealth(), "warns first"));
		helper.runAfterDelay(45, () -> {
			check(helper, target.getHealth() < target.getMaxHealth(), "rammed");
			helper.succeed();
		});
	}

	@GameTest
	public void onHitAndAuraModifiers(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 3, 1);
		Zombie zombie = plain(helper, EntityTypes.ZOMBIE, 2, 1);
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of(new ModifierRoll("launching", 5, 10), new ModifierRoll("famishing", 10, 10), new ModifierRoll("fatiguing", 10, 10))));
		zombie.doHurtTarget(helper.getLevel(), target);
		check(helper, target.getDeltaMovement().y > 0.7, "launched: " + target.getDeltaMovement().y);
		check(helper, target.getEffect(MobEffects.HUNGER).getAmplifier() == 4, "hungry");
		var player = helper.makeMockServerPlayerInLevel();
		player.snapTo(zombie.position());
		MobAbilities.tick(zombie);
		check(helper, player.hasEffect(MobEffects.MINING_FATIGUE), "fatigued");
		check(helper, zombie.getAttributeValue(Attributes.MAX_HEALTH) == 20, "common health");
		helper.succeed();
	}
}
