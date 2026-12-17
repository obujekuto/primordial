package obujekuto.primordial;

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
import obujekuto.primordial.level.MobLevels;
import obujekuto.primordial.mob.MobAbilities;
import obujekuto.primordial.mob.Stun;
import obujekuto.primordial.rarity.ModifierRoll;
import obujekuto.primordial.rarity.Rarity;

public class MobAbilityGameTest {
	@GameTest
	public void stunHoldsMobsAndPlayersBriefly(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		// a plain mob: a randomly rolled Unstoppable would make it immune
		MobLevels.assign(zombie, new MobData(1, Rarity.COMMON, List.of()));
		helper.assertTrue(Stun.apply(zombie) && Stun.stunned(zombie), Component.literal("mob stunned"));
		helper.assertFalse(Stun.apply(zombie), Component.literal("no chained mob stuns"));
		Zombie unstoppable = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 2, 1));
		MobLevels.assign(unstoppable, new MobData(30, Rarity.UNCOMMON, List.of(new ModifierRoll("unstoppable", 1))));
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
		MobLevels.assign(warder, new MobData(40, Rarity.RARE, List.of(new ModifierRoll("warding", 4))));
		Zombie ally = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(2, 2, 1));
		MobLevels.assign(ally, new MobData(40, Rarity.COMMON, List.of()));
		warder.setTarget(golem);
		warder.tickCount = 0;
		MobAbilities.tick(warder);
		var resistance = ally.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
		helper.assertTrue(resistance != null && resistance.getAmplifier() == obujekuto.primordial.core.config.PrimordialConfig.get().levels().wardingAmplifier(),
				Component.literal("ally warded: " + resistance + ", target " + warder.getTarget()));
		helper.assertFalse(warder.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE), Component.literal("caster not warded"));
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void stormcallerBoltsHitOnlyTheTarget(GameTestHelper helper) {
		Zombie caster = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobLevels.assign(caster, new MobData(40, Rarity.RARE, List.of(new ModifierRoll("stormcaller", 1), new ModifierRoll("stunning", 1))));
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
		MobLevels.assign(zombie, new MobData(40, Rarity.RARE, List.of(new ModifierRoll("grievous", 8))));
		MobAbilities.tick(zombie);
		player.setHealth(2);
		player.heal(100);
		helper.assertTrue(player.getHealth() <= player.getMaxHealth() / 2 + 1e-4, Component.literal("capped at half"));
		helper.succeed();
	}

	@GameTest
	public void etherealIgnoresFarAttackers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 2, 1));
		MobLevels.assign(zombie, new MobData(40, Rarity.RARE, List.of(new ModifierRoll("ethereal", 3))));
		player.snapTo(zombie.position().add(8, 0, 0));
		float before = zombie.getHealth();
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 4);
		helper.assertTrue(zombie.getHealth() == before, Component.literal("no damage from 8 blocks"));
		player.snapTo(zombie.position().add(1, 0, 0));
		zombie.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 4);
		helper.assertTrue(zombie.getHealth() < before, Component.literal("damage up close"));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void bombardierFireballsNeverBurn(GameTestHelper helper) {
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 3; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
			}
		}
		Zombie owner = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(0, 2, 0));
		MobLevels.assign(owner, new MobData(1, Rarity.COMMON, List.of()));
		var target = helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(1, 2, 1));
		target.setNoAi(true);
		MobLevels.assign(target, new MobData(1, Rarity.COMMON, List.of()));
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
}
