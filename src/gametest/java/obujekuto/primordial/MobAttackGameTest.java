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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.mob.MobAbilities;
import obujekuto.primordial.mob.MobAttacks;
import obujekuto.primordial.mob.MobRarity;
import obujekuto.primordial.mob.Stun;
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
	private static Zombie caster(GameTestHelper helper, String modifier, LivingEntity target) {
		Zombie zombie = plain(helper, EntityTypes.ZOMBIE, 1, 1);
		MobRarity.assign(zombie, new MobData(Rarity.EPIC, List.of(modifier, "brutal", "stunning")));
		zombie.setTarget(target);
		return zombie;
	}

	/** The modifier's configured value, so tuning it doesn't break the tests. */
	private static double value(String modifier) {
		return obujekuto.primordial.core.config.PrimordialConfig.get().mobModifiers().get(modifier).value();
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
		Zombie zombie = caster(helper, "fanged", target);
		MobAbilities.tick(zombie);
		helper.assertEntityNotPresent(EntityTypes.EVOKER_FANGS);
		helper.runAfterDelay(60, () -> {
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
		Zombie zombie = caster(helper, "booming", target);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(20, () -> check(helper, target.getHealth() == target.getMaxHealth(), "charges first"));
		helper.runAfterDelay(40, () -> {
			check(helper, Math.abs(target.getMaxHealth() - target.getHealth() - value("booming")) < 0.01, "took " + (target.getMaxHealth() - target.getHealth()));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void boomStopsAtAWall(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 5, 1);
		Zombie zombie = caster(helper, "booming", target);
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
		Zombie zombie = caster(helper, "vexing", target);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(25, () -> {
			List<Vex> vexes = helper.getLevel().getEntitiesOfClass(Vex.class, zombie.getBoundingBox().inflate(16), vex -> vex.getOwner() == zombie);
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
		});
	}

	@GameTest(maxTicks = 700)
	public void illusoryHidesAmongFourDecoys(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 6);
		Zombie zombie = caster(helper, "illusory", target);
		// the wait is long enough to burn in daylight
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
		zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
		MobAbilities.tick(zombie);
		check(helper, !zombie.isInvisible(), "casts first");
		helper.runAfterDelay(25, () -> {
			List<Zombie> decoys = decoys(helper, zombie);
			helper.assertValueEqual(decoys.size(), 4, Component.literal("decoys"));
			check(helper, zombie.isInvisible() && MobAttacks.hidesEquipment(zombie), "the mob is hidden, sword too");
			Zombie first = decoys.getFirst();
			check(helper, !first.isInvisible() && first.getMainHandItem().is(Items.IRON_SWORD), "a decoy shows it");
			check(helper, first.getCustomName().equals(zombie.getCustomName()), "same nameplate");
			check(helper, !first.shouldBeSaved() && zombie.shouldBeSaved(), "only the mob is saved");
			check(helper, !first.canBeHitByProjectile(), "arrows pass");
			first.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(target), 5);
			check(helper, first.getHealth() == first.getMaxHealth() && !first.isRemoved(), "can't be hurt");
			zombie.setYRot(90);
			zombie.setPos(zombie.position().add(1, 0, 0));
			zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(target), 1);
			helper.runAfterDelay(3, () -> check(helper, decoys.stream().allMatch(decoy -> decoy.distanceTo(zombie) < 0.6), "a hit pulls them in"));
			helper.runAfterDelay(20, () -> check(helper, decoys.stream().anyMatch(decoy -> decoy.distanceTo(zombie) > 0.6), "and they spread out again"));
			helper.runAfterDelay((long) (value("illusory") * 20) + 10, () -> {
				check(helper, decoys.stream().allMatch(Mob::isRemoved), "gone after their time");
				check(helper, zombie.isAlive() && !zombie.isInvisible() && !MobAttacks.hidesEquipment(zombie), "the mob is back");
				helper.assertEntityNotPresent(EntityTypes.ITEM);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 300)
	public void aPlayersHitRevealsAnIllusoryMob(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 6);
		Zombie zombie = caster(helper, "illusory", target);
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
		var player = helper.makeMockServerPlayerInLevel();
		int wait = (int) (obujekuto.primordial.core.config.PrimordialConfig.get().combat().illusoryHitCooldownSeconds() * 20);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(25, () -> {
			List<Zombie> decoys = decoys(helper, zombie);
			helper.assertValueEqual(decoys.size(), 4, Component.literal("decoys"));
			zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1);
			helper.runAfterDelay(2, () -> check(helper, !zombie.isInvisible() && decoys.stream().allMatch(Mob::isRemoved), "revealed"));
			helper.runAfterDelay(wait - 2, () -> check(helper, !zombie.isInvisible() && decoys(helper, zombie).isEmpty(), "not again before the wait"));
			helper.runAfterDelay(wait + 1, () -> MobAbilities.tick(zombie));
			helper.runAfterDelay(wait + 26, () -> {
				check(helper, zombie.isInvisible() && decoys(helper, zombie).size() == 4, "hidden again");
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 60)
	public void decoysGoWithTheMob(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 6);
		Zombie zombie = caster(helper, "illusory", target);
		MobAbilities.tick(zombie);
		helper.runAfterDelay(25, () -> {
			List<Zombie> decoys = decoys(helper, zombie);
			helper.assertValueEqual(decoys.size(), 4, Component.literal("decoys"));
			zombie.kill(helper.getLevel());
			helper.runAfterDelay(3, () -> {
				check(helper, decoys.stream().allMatch(Mob::isRemoved), "gone with it");
				helper.succeed();
			});
		});
	}

	private static List<Zombie> decoys(GameTestHelper helper, Zombie zombie) {
		return helper.getLevel().getEntitiesOfClass(Zombie.class, zombie.getBoundingBox().inflate(8),
				other -> MobAttacks.isDecoy(other) && other.getCustomName().equals(zombie.getCustomName()));
	}

	@GameTest(maxTicks = 900)
	public void homingBulletLiftsForItsTime(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 5, 4);
		Zombie zombie = caster(helper, "homing", target);
		MobAbilities.tick(zombie);
		helper.assertEntityPresent(EntityTypes.SHULKER_BULLET);
		// a bullet may break on a block on its way: the mob then shoots again
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000));
		helper.onEachTick(() -> {
			if (helper.getTick() % 20 == 0) {
				MobAbilities.tick(zombie);
			}
		});
		helper.succeedWhen(() -> {
			var levitation = target.getEffect(MobEffects.LEVITATION);
			check(helper, levitation != null && levitation.getDuration() <= value("homing") * 20, "Levitation");
		});
	}

	@GameTest(maxTicks = 100)
	public void draconicCloudHurtsOnlyTheTarget(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.IRON_GOLEM, 6, 1);
		var bystander = plain(helper, EntityTypes.PIG, 6, 2);
		Zombie zombie = caster(helper, "draconic", target);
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
		Zombie zombie = caster(helper, "brewing", target);
		MobAbilities.tick(zombie);
		helper.succeedWhen(() -> check(helper, target.hasEffect(MobEffects.POISON), "poisoned"));
	}

	@GameTest(maxTicks = 100)
	public void windChargeThrowsTheTarget(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 5, 1);
		target.setNoAi(false);
		Zombie zombie = caster(helper, "gusting", target);
		double y = target.getY();
		MobAbilities.tick(zombie);
		helper.succeedWhen(() -> check(helper, target.getY() > y + 0.3 || target.getX() > helper.absoluteVec(new Vec3(7, 2, 1)).x, "thrown"));
	}

	@GameTest(maxTicks = 100)
	public void rammingChargesAfterAWarning(GameTestHelper helper) {
		floor(helper);
		var target = plain(helper, EntityTypes.COW, 6, 1);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of("ramming")));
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
		MobRarity.assign(zombie, new MobData(Rarity.COMMON, List.of("launching", "famishing", "fatiguing")));
		zombie.doHurtTarget(helper.getLevel(), target);
		check(helper, target.getDeltaMovement().y > 0.2, "launched: " + target.getDeltaMovement().y);
		check(helper, target.getEffect(MobEffects.HUNGER).getAmplifier() == 4, "hungry");
		var player = helper.makeMockServerPlayerInLevel();
		player.snapTo(zombie.position());
		MobAbilities.tick(zombie);
		check(helper, player.hasEffect(MobEffects.MINING_FATIGUE), "fatigued");
		check(helper, zombie.getAttributeValue(Attributes.MAX_HEALTH) == 20, "common health");
		helper.succeed();
	}
}
