package obujekuto.primordial;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import obujekuto.primordial.item.ItemEffects;

public class ItemEffectGameTest {
	private static ServerPlayer playerHolding(GameTestHelper helper, ItemStack weapon) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
		return player;
	}

	private static Pig pig(GameTestHelper helper) {
		return helper.spawn(EntityTypes.PIG, new BlockPos(1, 2, 1));
	}

	@GameTest
	public void vampiricHealsAShareOfDamageDealt(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric");
		ServerPlayer player = playerHolding(helper, sword);
		player.setHealth(2);
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2 + 4 * 0.15f, Component.literal("health after a 4 damage hit at rank X"));
		helper.succeed();
	}

	@GameTest
	public void vampiricHealsAtMostACapEachSecond(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric"));
		player.setHealth(2);
		for (int i = 0; i < 20; i++) {
			helper.spawn(EntityTypes.IRON_GOLEM, new BlockPos(1, 2, 1)).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		}
		double cap = obujekuto.primordial.core.config.PrimordialConfig.get().combat().vampiricMaxPerSecond();
		helper.assertTrue(player.getHealth() <= 2 + cap + 1e-4, Component.literal("at most " + cap + " a second: " + player.getHealth()));
		helper.succeed();
	}

	@GameTest
	public void brokenWeaponsHaveNoEffects(GameTestHelper helper) {
		ItemStack sword = TestItems.enchanted(helper, Items.IRON_SWORD, 10, "vampiric");
		sword.setDamageValue(sword.getMaxDamage());
		ServerPlayer player = playerHolding(helper, sword);
		player.setHealth(2);
		pig(helper).hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4);
		helper.assertValueEqual(player.getHealth(), 2f, Component.literal("no healing from a Broken sword"));
		helper.succeed();
	}

	@GameTest
	public void venomousPoisonsTheTarget(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 1, "venomous"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertValueEqual(pig.getEffect(MobEffects.POISON).getDuration(), 122, Component.literal("6 seconds of Poison"));
		helper.succeed();
	}

	@GameTest
	public void everyFreezingHitFreezes(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "frostbitten"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.assertTrue(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing applied"));
		pig.removeEffect(MobEffects.FREEZING);
		helper.assertTrue(pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 3), Component.literal("second hit lands"));
		helper.assertTrue(pig.hasEffect(MobEffects.FREEZING), Component.literal("Freezing again"));
		helper.succeed();
	}

	@GameTest
	public void savageAddsToTheCritMultiplier(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "savage"));
		helper.assertValueEqual(ItemEffects.critMultiplier(1.5f, player), 2f, Component.literal("crit multiplier at rank X"));
		helper.succeed();
	}

	@GameTest
	public void beheadingDropsTheHead(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_AXE, TestItems.certain("beheading"), "beheading"));
		for (var type : List.of(EntityTypes.CREEPER, EntityTypes.COW)) {
			var mob = helper.spawnWithNoFreeWill(type, new BlockPos(1, 2, 1));
			// a modifier could dodge the hit, and other tests' kills nearby tire the area
			obujekuto.primordial.mob.MobRarity.assign(mob, obujekuto.primordial.core.data.MobData.COMMON);
			mob.setHealth(mob.getMaxHealth());
			helper.getLevel().getDataStorage().set(obujekuto.primordial.loot.AreaFatigue.TYPE, new obujekuto.primordial.loot.AreaFatigue());
			mob.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000);
		}
		helper.assertItemEntityPresent(Items.CREEPER_HEAD);
		helper.succeed();
	}

	@GameTest
	public void swiftSwordsDontSweep(GameTestHelper helper) throws ReflectiveOperationException {
		// a mock player's attack never recharges, so ask the game's own check about a full one
		var sweeps = net.minecraft.world.entity.player.Player.class.getDeclaredMethod("isSweepAttack", boolean.class, boolean.class, boolean.class);
		sweeps.setAccessible(true);
		ServerPlayer player = playerHolding(helper, new ItemStack(Items.IRON_SWORD));
		player.setOnGround(true);
		helper.assertTrue((boolean) sweeps.invoke(player, true, false, false), Component.literal("a plain sword sweeps"));
		player.setItemInHand(InteractionHand.MAIN_HAND, TestItems.enchanted(helper, Items.IRON_SWORD, 1, "swift_strike"));
		helper.assertFalse((boolean) sweeps.invoke(player, true, false, false), Component.literal("a Swift one doesn't"));
		helper.succeed();
	}

	@GameTest
	public void briskLeggingsAddSpeed(GameTestHelper helper) {
		var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 1));
		var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
		double before = pig.getAttributeValue(speed);
		pig.setItemSlot(EquipmentSlot.LEGS, TestItems.enchanted(helper, Items.IRON_LEGGINGS, 10, "brisk"));
		helper.succeedWhen(() -> helper.assertTrue(Math.abs(pig.getAttributeValue(speed) / before - 1.1) < 1e-6, Component.literal("10% faster at rank X")));
	}

	@GameTest
	public void smeltingTools(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		ItemStack pickaxe = TestItems.enchanted(helper, Items.IRON_PICKAXE, TestItems.certain("smelting"), "smelting");
		List<ItemStack> drops = ItemEffects.blockDrops(List.of(new ItemStack(Items.RAW_IRON, 2)), helper.getLevel(), player, pickaxe);
		helper.assertTrue(drops.size() == 1 && drops.get(0).is(Items.IRON_NUGGET) && drops.get(0).getCount() == 2, Component.literal("smelted: " + drops));
		helper.succeed();
	}


	@GameTest(maxTicks = 60)
	public void magneticPullsItemsWithinItsRadius(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, TestItems.enchanted(helper, Items.IRON_CHESTPLATE, 10, "magnetic"));
		player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
		ItemEntity item = new ItemEntity(helper.getLevel(), player.getX() + 4, player.getY(), player.getZ(), new ItemStack(Items.COBBLESTONE));
		helper.getLevel().addFreshEntity(item);
		double start = item.distanceTo(player);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(item.isRemoved() || item.distanceTo(player) < start - 1, Component.literal("item pulled, distance " + item.distanceTo(player)));
			helper.succeed();
		});
	}

	@GameTest
	public void executingHitsHarderBelowAThirdOfHealth(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "executing"));
		Pig pig = pig(helper);
		helper.assertValueEqual(ItemEffects.executeDamage(10, pig, player.damageSources().playerAttack(player)), 10f, Component.literal("healthy pig"));
		pig.setHealth(pig.getMaxHealth() * 0.2f);
		helper.assertValueEqual(ItemEffects.executeDamage(10, pig, player.damageSources().playerAttack(player)), 13f, Component.literal("wounded pig at rank X"));
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void markingMarksOneTargetAtATime(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.BOW, 10, "marking"));
		var arrow = player.damageSources().playerAttack(player);
		Pig first = pig(helper);
		Pig second = pig(helper);
		first.hurtServer(helper.getLevel(), arrow, 1);
		helper.assertValueEqual(first.getHealth(), first.getMaxHealth() - 1, Component.literal("health after the hit that marks"));
		helper.assertValueEqual(first.getEffect(MobEffects.GLOWING).getDuration(), 200, Component.literal("glows for 10 s"));
		// past the hit cooldown
		helper.runAfterDelay(20, () -> {
			first.hurtServer(helper.getLevel(), helper.getLevel().damageSources().thorns(second), 1);
			helper.assertTrue(Math.abs(first.getMaxHealth() - first.getHealth() - 2.3) < 1e-4, Component.literal("reflected damage counts too, health " + first.getHealth()));
			second.hurtServer(helper.getLevel(), arrow, 1);
			helper.assertFalse(first.hasEffect(MobEffects.GLOWING), Component.literal("the first target stops glowing"));
			helper.assertValueEqual(ItemEffects.markedDamage(10, first), 10f, Component.literal("the first target's damage"));
			helper.assertValueEqual(ItemEffects.markedDamage(10, second), 13f, Component.literal("the second target's damage"));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void marksCountOnceForElementHits(GameTestHelper helper) {
		ServerPlayer marker = playerHolding(helper, TestItems.enchanted(helper, Items.BOW, 10, "marking"));
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.IRON_SWORD, 10, "venomous"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), marker.damageSources().playerAttack(marker), 1);
		helper.runAfterDelay(20, () -> {
			pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2);
			helper.runAfterDelay(130, () -> {
				helper.assertTrue(Math.abs(pig.getMaxHealth() - pig.getHealth() - 1 - 2.6 * 1.7) < 1e-2, Component.literal("2 physical and 70% of it as poison, both 30% higher, health " + pig.getHealth()));
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 260)
	public void marksRunOutAfterTenSeconds(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, TestItems.enchanted(helper, Items.BOW, 1, "marking"));
		Pig pig = pig(helper);
		pig.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1);
		helper.runAfterDelay(100, () -> {
			helper.assertValueEqual(ItemEffects.markedDamage(100, pig), 103f, Component.literal("marked at rank I"));
			helper.runAfterDelay(110, () -> {
				helper.assertValueEqual(ItemEffects.markedDamage(100, pig), 100f, Component.literal("mark over"));
				helper.succeed();
			});
		});
	}

	@GameTest
	public void resilientShortensHarmfulEffects(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, TestItems.enchanted(helper, Items.IRON_CHESTPLATE, 10, "resilient"));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.POISON, 100));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SPEED, 100));
		helper.assertValueEqual(player.getEffect(MobEffects.POISON).getDuration(), 75, Component.literal("Poison 25% shorter at rank X"));
		helper.assertValueEqual(player.getEffect(MobEffects.SPEED).getDuration(), 100, Component.literal("Speed untouched"));
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void surefootedBootsGripIceOnly(GameTestHelper helper) {
		var friction = net.minecraft.world.entity.ai.attributes.Attributes.FRICTION_MODIFIER;
		for (int x = 0; x < 6; x++) {
			for (int z = 0; z < 3; z++) {
				helper.setBlock(new BlockPos(x, 1, z), x < 3 ? net.minecraft.world.level.block.Blocks.ICE : net.minecraft.world.level.block.Blocks.STONE);
			}
		}
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.FEET, TestItems.enchanted(helper, Items.IRON_BOOTS, 10, "surefooted"));
		player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 1.5)));
		helper.runAfterDelay(3, () -> {
			// vanilla's formula: 1 - (1 - block friction) x modifier
			double slip = 1 - (1 - 0.98) * player.getAttributeValue(friction);
			helper.assertTrue(Math.abs(slip - 0.6) < 1e-3, Component.literal("ice like ordinary ground at rank X: " + slip));
			player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 2, 1.5)));
			helper.runAfterDelay(3, () -> {
				helper.assertValueEqual(player.getAttributeValue(friction), 1.0, Component.literal("stone untouched"));
				player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 1.5)));
				player.setKnownMovement(new net.minecraft.world.phys.Vec3(0.28, 0, 0));
				helper.runAfterDelay(1, () -> {
					helper.assertValueEqual(player.getAttributeValue(friction), 1.0, Component.literal("lets go before stepping off"));
					helper.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 40)
	public void nightsightHelmetsGiveNightVision(GameTestHelper helper) {
		ServerPlayer player = playerHolding(helper, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.HEAD, TestItems.enchanted(helper, Items.IRON_HELMET, 1, "nightsight"));
		helper.succeedWhen(() -> helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), Component.literal("Night Vision")));
	}
}
