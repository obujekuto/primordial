package obujekuto.primordial;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.temperature.BodyTemperature;

public class TemperatureGameTest {
	private static ServerPlayer playerAt(GameTestHelper helper, BlockPos pos) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
		player.snapTo(at.x, at.y, at.z, 0, 0);
		return player;
	}

	@GameTest
	public void campfireWarms(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		double cold = BodyTemperature.environment(player);
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.CAMPFIRE);
		double warm = BodyTemperature.environment(player);
		double near = BodyTemperature.heatSource(player);
		helper.assertTrue(near > 25, Component.literal("a campfire next to you is nearly +30"));
		helper.assertValueEqual(warm, Math.min(cold + BodyTemperature.heatSource(player), 38), Component.literal("but warms only up to 38 °C"));
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.AIR);
		helper.setBlock(new BlockPos(5, 2, 1), Blocks.CAMPFIRE);
		double far = BodyTemperature.heatSource(player);
		helper.assertTrue(far > 0 && far < near, Component.literal("weaker further away, got " + far));
		helper.succeed();
	}

	@GameTest
	public void waterCools(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		double dry = BodyTemperature.environment(player);
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER);
		helper.setBlock(new BlockPos(1, 3, 1), Blocks.WATER);
		player.baseTick();
		helper.assertTrue(player.isInWater(), Component.literal("in water"));
		helper.assertValueEqual(BodyTemperature.environment(player) - dry, -5.0, Component.literal("water is −5 °C"));
		helper.succeed();
	}

	@GameTest
	public void leatherInsulatesAndHeatsInWarmth(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		helper.assertValueEqual(BodyTemperature.insulation(player), 50, Component.literal("leather keeps 50 °C of cold out"));
		helper.succeed();
	}

	@GameTest
	public void netheriteShieldsFromHeat(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
		helper.assertValueEqual(BodyTemperature.insulation(player), -50, Component.literal("netherite keeps 50 °C of heat out"));
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWetness(90));
		helper.assertValueEqual(BodyTemperature.effectiveInsulation(player), -50.0, Component.literal("a heat shield stays when wet"));
		helper.succeed();
	}

	@GameTest
	public void coldSlowsAndRecovers(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(-55));
		BodyTemperature.tick(player);
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed, Component.literal("Cold is slower"));
		helper.assertTrue(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature() > -55 || BodyTemperature.environment(player) < -55,
				Component.literal("body moves toward the environment"));
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(15));
		BodyTemperature.tick(player);
		helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, Component.literal("speed back when comfortable"));
		helper.succeed();
	}

	@GameTest
	public void swimmingSoaksAndFireDries(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER);
		helper.setBlock(new BlockPos(1, 3, 1), Blocks.WATER);
		player.baseTick();
		helper.assertTrue(player.isUnderWater(), Component.literal("under water"));
		helper.assertValueEqual(BodyTemperature.wetnessChange(player), 10.0, Component.literal("swimming wets 10 per second"));
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
		helper.setBlock(new BlockPos(1, 3, 1), Blocks.AIR);
		player.baseTick();
		double drying = BodyTemperature.wetnessChange(player);
		helper.assertTrue(drying < 0, Component.literal("dries out of water"));
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.CAMPFIRE);
		helper.assertTrue(BodyTemperature.wetnessChange(player) < drying - 2, Component.literal("dries faster by a fire"));
		helper.succeed();
	}

	@GameTest
	public void powderSnowWetsAndWaterproofHelps(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.isInPowderSnow = true;
		helper.assertValueEqual(BodyTemperature.wetnessChange(player), 2.0, Component.literal("powder snow wets 2 per second"));
		player.setItemSlot(EquipmentSlot.FEET, TestItems.enchanted(helper, Items.LEATHER_BOOTS, 10, "water_repellent"));
		helper.assertTrue(Math.abs(BodyTemperature.wetnessChange(player) - 1.6) < 1e-9, Component.literal("Waterproof X keeps out 20%"));
		helper.succeed();
	}

	@GameTest
	public void wetnessWeakensInsulation(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		double dry = BodyTemperature.effectiveInsulation(player);
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWetness(30));
		helper.assertTrue(Math.abs(BodyTemperature.effectiveInsulation(player) - dry * 0.5) < 1e-9, Component.literal("Wet halves insulation"));
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWetness(90));
		helper.assertTrue(BodyTemperature.effectiveInsulation(player) < 0, Component.literal("Drenched is negative"));
		helper.succeed();
	}

	private static void setBody(ServerPlayer player, double body) {
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(body));
	}

	@GameTest
	public void freezingBodyFreezesEvenInLeather(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		helper.assertTrue(player.canFreeze(), Component.literal("leather no longer stops freezing"));
		setBody(player, -40);
		BodyTemperature.tick(player);
		helper.assertTrue(player.hasEffect(MobEffects.FREEZING), Component.literal("below -28 °C the Freezing effect starts"));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void heatStrokeBlindsThenHurtsButNotWhileBurning(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		// mock players are creative, and no player can be hurt before their client has loaded the world
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		helper.runAfterDelay(61, () -> heatStroke(helper, player));
	}

	private static void heatStroke(GameTestHelper helper, ServerPlayer player) {
		float health = player.getMaxHealth();
		player.setHealth(health);
		for (int second = 0; second < 6; second++) {
			setBody(player, 90);
			BodyTemperature.tick(player);
		}
		helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), Component.literal("Blindness"));
		helper.assertValueEqual(player.getHealth(), health, Component.literal("no damage during the delay"));
		player.igniteForSeconds(5);
		setBody(player, 90);
		BodyTemperature.tick(player);
		helper.assertValueEqual(player.getHealth(), health, Component.literal("fire hurts instead"));
		player.clearFire();
		for (int second = 0; second < 2; second++) {
			setBody(player, 90);
			BodyTemperature.tick(player);
		}
		helper.assertTrue(player.getHealth() < health && player.getHealth() >= health - 2, Component.literal("heat stroke hurts, at most 2"));
		helper.succeed();
	}

	@GameTest
	public void freezingHitChillsAndInsulationShortensIt(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		setBody(player, 0);
		ItemEffects.freezingHit(player);
		helper.assertValueEqual(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), -10.0, Component.literal("chilled by 10"));
		helper.assertValueEqual(player.getEffect(MobEffects.FREEZING).getDuration(), 70,
				Component.literal("50 insulation cuts half of the 7 seconds"));
		helper.succeed();
	}
}
