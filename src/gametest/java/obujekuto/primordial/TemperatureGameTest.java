package obujekuto.primordial;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.core.data.PrimordialData;
import obujekuto.primordial.item.ItemEffects;
import obujekuto.primordial.temperature.BodyTemperature;

public class TemperatureGameTest {
	private static ServerPlayer playerAt(GameTestHelper helper, BlockPos pos) {
		// the helper's own mock player always says it's in Creative, whatever its game mode is set to
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.CREATIVE);
		unprotect(player);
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
		helper.assertValueEqual(near, 16.0, Component.literal("a campfire next to you is +16"));
		helper.assertValueEqual(warm, Math.max(cold, Math.min(cold + near, 20)), Component.literal("but warms only up to 20 °C"));
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.AIR);
		helper.setBlock(new BlockPos(5, 2, 1), Blocks.CAMPFIRE);
		double far = BodyTemperature.heatSource(player);
		helper.assertTrue(far > 0 && far < near, Component.literal("weaker further away, got " + far));
		helper.succeed();
	}

	@GameTest
	public void soulCampfireIsWarmest(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.CAMPFIRE);
		double campfire = BodyTemperature.heatSource(player);
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.SOUL_CAMPFIRE);
		double soul = BodyTemperature.heatSource(player);
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
		double furnace = BodyTemperature.heatSource(player);
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.FURNACE);
		helper.assertTrue(soul > campfire && campfire > furnace, Component.literal(soul + " > " + campfire + " > " + furnace));
		helper.assertValueEqual(BodyTemperature.heatSource(player), 0.0, Component.literal("an unlit furnace gives nothing"));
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
	public void leatherInsulates(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.LEATHER_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		helper.assertValueEqual(BodyTemperature.insulation(player), 40.0, Component.literal("leather keeps 40 °C of cold out"));
		helper.succeed();
	}

	@GameTest
	public void plateInsulatesLittle(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
		helper.assertValueEqual(BodyTemperature.insulation(player), 0.0, Component.literal("netherite adds nothing"));
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.COPPER_HELMET));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
		helper.assertValueEqual(BodyTemperature.insulation(player), 9.0, Component.literal("copper 4, iron 3, diamond 2, gold 0"));
		helper.succeed();
	}

	@GameTest
	public void coldSlowsAndRecovers(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setGameMode(GameType.SURVIVAL);
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(-55));
		BodyTemperature.tick(player);
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed, Component.literal("Cold is slower"));
		helper.assertTrue(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature() > -55 || BodyTemperature.environment(player) < -55,
				Component.literal("body moves toward the environment"));
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(15));
		BodyTemperature.tick(player);
		helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, Component.literal("speed back when comfortable"));
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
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
		helper.assertTrue(BodyTemperature.wetnessChange(player) < drying - 0.5, Component.literal("dries faster by a fire"));
		helper.succeed();
	}

	@GameTest
	public void powderSnowWetsAndWaterproofHelps(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.isInPowderSnow = true;
		helper.assertValueEqual(BodyTemperature.wetnessChange(player), 2.0, Component.literal("powder snow wets 2 per second"));
		player.setItemSlot(EquipmentSlot.FEET, TestItems.enchanted(helper, Items.LEATHER_BOOTS, 10, "water_repellent"));
		helper.assertTrue(Math.abs(BodyTemperature.wetnessChange(player) - 1.6) < 1e-9, Component.literal("Waterproof X keeps out 20%"));
		player.isInPowderSnow = false;
		double waterproof = BodyTemperature.wetnessChange(player);
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		double plain = BodyTemperature.wetnessChange(player);
		helper.assertTrue(plain < 0 && Math.abs(waterproof - plain * 1.2) < 1e-9, Component.literal("Waterproof X dries 20% faster"));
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
		helper.assertValueEqual(BodyTemperature.effectiveInsulation(player), 0.0, Component.literal("Drenched leaves nothing"));
		helper.succeed();
	}

	@GameTest
	public void wetnessRisesInWholePoints(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.isInPowderSnow = true;
		for (int second = 0; second < 5; second++) {
			BodyTemperature.tick(player);
		}
		helper.assertValueEqual(player.getAttachedOrCreate(PrimordialData.PLAYER).wetness(), 10, Component.literal("5 seconds in powder snow"));
		helper.succeed();
	}

	private static void unprotect(ServerPlayer player) {
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withProtection(0));
	}

	private static void setBody(ServerPlayer player, double body) {
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withTemperature(body));
	}

	@GameTest
	public void freezingBodyFreezesEvenInLeather(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setGameMode(GameType.SURVIVAL);
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
		helper.assertTrue(player.canFreeze(), Component.literal("leather no longer stops freezing"));
		setBody(player, -40);
		BodyTemperature.tick(player);
		helper.assertTrue(player.hasEffect(MobEffects.FREEZING), Component.literal("from -20 °C the Freezing effect starts"));
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
		helper.succeed();
	}

	@GameTest
	public void freezingAndOverheatingNameTheDamageZones(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setGameMode(GameType.SURVIVAL);
		setBody(player, -18);
		BodyTemperature.tick(player);
		helper.assertValueEqual(BodyTemperature.state(player), obujekuto.primordial.temperature.TemperatureState.FRIGID, Component.literal("-18 °C"));
		helper.assertFalse(player.hasEffect(MobEffects.FREEZING), Component.literal("no freezing while only Frigid"));
		helper.assertTrue(player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(Primordial.id("temperature_speed")) != null,
				Component.literal("Frigid slows"));
		setBody(player, -40);
		BodyTemperature.tick(player);
		helper.assertValueEqual(BodyTemperature.state(player), obujekuto.primordial.temperature.TemperatureState.FREEZING, Component.literal("-40 °C"));
		helper.assertTrue(player.hasEffect(MobEffects.FREEZING), Component.literal("Freezing freezes"));
		helper.assertTrue(player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getModifier(Primordial.id("temperature_speed")) != null,
				Component.literal("Freezing still slows"));
		setBody(player, 44);
		player.tickCount = 100;
		BodyTemperature.tick(player);
		helper.assertValueEqual(BodyTemperature.state(player), obujekuto.primordial.temperature.TemperatureState.HOT, Component.literal("44 °C"));
		helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Primordial.id("temperature_speed")) != null
				&& player.getAttribute(Attributes.BLOCK_BREAK_SPEED).getModifier(Primordial.id("temperature_mining")) != null, Component.literal("Hot slows"));
		helper.assertFalse(player.hasEffect(MobEffects.DARKNESS), Component.literal("no Darkness between pulses"));
		// it cooled a little since
		setBody(player, 44);
		player.tickCount = 400;
		BodyTemperature.tick(player);
		helper.assertTrue(player.hasEffect(MobEffects.DARKNESS), Component.literal("a pulse of Darkness every 20 seconds"));
		helper.assertFalse(player.hasEffect(MobEffects.BLINDNESS), Component.literal("no heat stroke while only Hot"));
		setBody(player, 60);
		BodyTemperature.tick(player);
		helper.assertValueEqual(BodyTemperature.state(player), obujekuto.primordial.temperature.TemperatureState.OVERHEATING, Component.literal("60 °C"));
		helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS), Component.literal("Overheating starts heat stroke"));
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void heatStrokeBlindsThenHurtsButNotWhileBurning(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		// no player can be hurt before their client has loaded the world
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
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
		helper.succeed();
	}

	@GameTest
	public void freezingHitChillsAndInsulationShortensIt(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
		setBody(player, 0);
		int ticks = ItemEffects.freezingHit(player, 240);
		helper.assertValueEqual(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), -10.0, Component.literal("chilled by 10"));
		helper.assertValueEqual(ticks, 168, Component.literal("12 of leather's 40 cuts 30% of the 12 seconds"));
		ItemEffects.freezingHit(player, 240);
		helper.assertValueEqual(player.getAttachedOrCreate(PrimordialData.PLAYER).temperature(), -10.0, Component.literal("one chill per cooldown"));
		helper.succeed();
	}

	@GameTest
	public void hungerGrowsAwayFromComfortable(GameTestHelper helper) {
		// mock players are always creative, and creative players take no extra hunger
		ServerPlayer player = net.fabricmc.fabric.api.entity.FakePlayer.get(helper.getLevel());
		unprotect(player);
		setBody(player, 15);
		helper.assertValueEqual(BodyTemperature.scaleExhaustion(player, 1), 1f, Component.literal("Comfortable"));
		setBody(player, 0);
		helper.assertTrue(Math.abs(BodyTemperature.scaleExhaustion(player, 1) - 1.1f) < 1e-6, Component.literal("Cold +10%"));
		setBody(player, 42);
		helper.assertTrue(Math.abs(BodyTemperature.scaleExhaustion(player, 1) - 1.2f) < 1e-6, Component.literal("Hot +20%"));
		helper.assertValueEqual(BodyTemperature.shownSaturation(player, 5), 0f, Component.literal("the hunger bar shakes"));
		setBody(player, 15);
		helper.assertValueEqual(BodyTemperature.shownSaturation(player, 5), 5f, Component.literal("and stops when comfortable"));
		helper.succeed();
	}

	@GameTest
	public void onlySurvivalAndAdventureFeelTheTemperature(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		for (GameType mode : GameType.values()) {
			String name = mode.getName();
			for (double body : new double[] {-60, 80}) {
				player.setGameMode(GameType.SURVIVAL);
				setBody(player, body);
				BodyTemperature.tick(player);
				helper.assertTrue(speed.getModifier(Primordial.id("temperature_speed")) != null, Component.literal("slowed in Survival"));
				player.removeAllEffects();

				player.setGameMode(mode);
				setBody(player, body);
				player.isInPowderSnow = true;
				int wetness = player.getAttachedOrCreate(PrimordialData.PLAYER).wetness();
				BodyTemperature.tick(player);
				var data = player.getAttachedOrCreate(PrimordialData.PLAYER);
				helper.assertTrue(Math.abs(data.temperature()) < Math.abs(body), Component.literal(name + ": the temperature changes from " + body));
				helper.assertValueEqual(data.wetness(), wetness + 2, Component.literal(name + ": the wetness changes"));
				helper.assertValueEqual(speed.getModifier(Primordial.id("temperature_speed")) != null, mode.isSurvival(), Component.literal(name + ": slowed"));
				helper.assertValueEqual(player.hasEffect(body < 0 ? MobEffects.FREEZING : MobEffects.BLINDNESS), mode.isSurvival(),
						Component.literal(name + ": effect at " + body));
				helper.assertValueEqual(BodyTemperature.scaleExhaustion(player, 1) > 1, mode.isSurvival(), Component.literal(name + ": extra hunger"));
			}
		}
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
		helper.succeed();
	}

	/** Back in Survival the damage waits as long as for anyone who just got that hot; Freezing's wait is vanilla's own. */
	@GameTest(maxTicks = 100)
	public void backInSurvivalHeatStrokeStartsOver(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		helper.runAfterDelay(61, () -> {
			player.setHealth(player.getMaxHealth());
			for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE, GameType.SURVIVAL}) {
				player.setGameMode(mode);
				for (int second = 0; second < 6; second++) {
					setBody(player, 90);
					BodyTemperature.tick(player);
				}
				helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), Component.literal("6 seconds in " + mode.getName()));
			}
			for (int second = 0; second < 3; second++) {
				setBody(player, 90);
				BodyTemperature.tick(player);
			}
			helper.assertTrue(player.getHealth() < player.getMaxHealth(), Component.literal("then it hurts again"));
			player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
			helper.succeed();
		});
	}

	@GameTest
	public void newAndRespawnedPlayersAreProtected(GameTestHelper helper) {
		var config = obujekuto.primordial.core.config.PrimordialConfig.get().temperature();
		ServerPlayer player = playerAt(helper, new BlockPos(1, 2, 1));
		player.setAttached(PrimordialData.PLAYER, obujekuto.primordial.core.data.PlayerData.DEFAULT);
		player.setGameMode(GameType.SURVIVAL);
		helper.assertValueEqual(protectedSeconds(helper, player), config.newPlayerProtection() * 60, Component.literal("seconds for a new player"));

		setBody(player, -60);
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withWetness(90));
		BodyTemperature.respawned(player);
		var data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		helper.assertValueEqual(data.temperature(), 15.0, Component.literal("a comfortable body"));
		helper.assertValueEqual(data.wetness(), 0, Component.literal("a dry body"));
		helper.assertValueEqual(protectedSeconds(helper, player), config.respawnProtection() * 60, Component.literal("seconds after a death"));

		player.setAttached(PrimordialData.PLAYER, data.withProtection(100_000));
		BodyTemperature.respawned(player);
		helper.assertValueEqual(player.getAttachedOrCreate(PrimordialData.PLAYER).protection().orElseThrow(), 100_000, Component.literal("a longer one is kept"));
		player.setGameMode(GameType.CREATIVE); // so mobs of other tests leave them alone
		helper.succeed();
	}

	/** Ticks a freezing player until temperature affects them. */
	private static int protectedSeconds(GameTestHelper helper, ServerPlayer player) {
		int seconds = 0;
		while (!BodyTemperature.affects(player)) {
			setBody(player, -60);
			BodyTemperature.tick(player);
			helper.assertFalse(player.hasEffect(MobEffects.FREEZING), Component.literal("no Freezing while protected"));
			helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Primordial.id("temperature_speed")) == null,
					Component.literal("not slowed while protected"));
			seconds++;
		}
		BodyTemperature.tick(player);
		helper.assertTrue(player.hasEffect(MobEffects.FREEZING), Component.literal("Freezing once it's over"));
		player.removeAllEffects();
		return seconds;
	}
}
