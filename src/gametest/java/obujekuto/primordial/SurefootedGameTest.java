package obujekuto.primordial;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.item.Surefooted;

/** Surefooted boots on slime, in cobwebs and in berry bushes. Ice is in {@link ItemEffectGameTest}. */
public class SurefootedGameTest {
	private static ServerPlayer player(GameTestHelper helper, int rank, Vec3 pos) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setItemSlot(EquipmentSlot.FEET, TestItems.enchanted(helper, Items.IRON_BOOTS, rank, "surefooted"));
		player.setPos(helper.absoluteVec(pos));
		return player;
	}

	/** What the player's client was sent since the last call, bundles unpacked. */
	private static List<Object> sent(ServerPlayer player) {
		try {
			var connection = ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
			connection.setAccessible(true);
			var channel = Connection.class.getDeclaredField("channel");
			channel.setAccessible(true);
			var messages = ((EmbeddedChannel) channel.get(connection.get(player.connection))).outboundMessages();
			List<Object> sent = messages.stream().flatMap(message -> {
				Stream.Builder<Object> packets = Stream.builder();
				if (message instanceof ClientboundBundlePacket bundle) {
					bundle.subPackets().forEach(packets::add);
				} else {
					packets.add(message);
				}
				return packets.build();
			}).toList();
			messages.clear();
			return sent;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean showed(List<Object> sent, BlockPos pos, Block block) {
		return sent.stream().anyMatch(packet -> packet instanceof ClientboundBlockUpdatePacket update && update.getPos().equals(pos) && update.getBlockState().is(block));
	}

	/** The pace a walker settles at with the game's own movement code, in blocks a tick. */
	private static double pace(GameTestHelper helper, Block floor, double share) {
		for (int x = 0; x < 3; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), floor);
			}
		}
		var walker = helper.spawnWithNoFreeWill(EntityTypes.PIG, new BlockPos(1, 2, 0));
		walker.setYRot(0);
		walker.setSpeed(0.02f * (float) (1 + (floor == Blocks.SLIME_BLOCK ? Surefooted.slimeSpeed(share) : 0)));
		walker.getAttribute(Attributes.FRICTION_MODIFIER).setBaseValue(1 + Surefooted.grip(floor.defaultBlockState(), share));
		double pace = 0;
		for (int i = 0; i < 40; i++) {
			Vec3 from = walker.position();
			walker.travel(new Vec3(0, 0, 1));
			walker.applyEffectsFromBlocks(from, walker.position());
			pace = walker.position().subtract(from).horizontalDistance();
		}
		walker.discard();
		return pace;
	}

	@GameTest
	public void slimeWalksLikeStoneAtRankX(GameTestHelper helper) {
		double stone = pace(helper, Blocks.STONE, 0);
		double slime = pace(helper, Blocks.SLIME_BLOCK, 0);
		double half = pace(helper, Blocks.SLIME_BLOCK, 0.5);
		double full = pace(helper, Blocks.SLIME_BLOCK, 1);
		helper.assertTrue(slime / stone < 0.35, "vanilla slime is slow: " + slime / stone);
		helper.assertTrue(Math.abs(half - (slime + stone) / 2) / stone < 0.02, "rank V takes half away: " + half / stone);
		helper.assertTrue(Math.abs(full / stone - 1) < 0.02, "rank X all of it: " + full / stone);
		helper.assertTrue(Math.abs(pace(helper, Blocks.BLUE_ICE, 1) / stone - 1) < 0.02, "blue ice too");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void slimeSpeedLeavesWithTheSlime(GameTestHelper helper) {
		helper.setBlock(new BlockPos(1, 1, 1), Blocks.SLIME_BLOCK);
		helper.setBlock(new BlockPos(4, 1, 1), Blocks.STONE);
		ServerPlayer player = player(helper, 10, new Vec3(1.5, 2, 1.5));
		double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.runAfterDelay(3, () -> {
			helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 1.5, "faster on slime");
			player.setShiftKeyDown(true);
			helper.runAfterDelay(2, () -> {
				helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, "not while sneaking");
				player.setShiftKeyDown(false);
				player.setPos(helper.absoluteVec(new Vec3(4.5, 2, 1.5)));
				helper.runAfterDelay(2, () -> {
					helper.assertValueEqual(player.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, "nor on stone");
					helper.succeed();
				});
			});
		});
	}

	@GameTest(maxTicks = 80)
	public void cobwebsAndBushesLetGoAtRankX(GameTestHelper helper) {
		BlockPos web = new BlockPos(1, 2, 1);
		BlockPos bush = new BlockPos(2, 2, 1);
		BlockPos far = new BlockPos(6, 2, 6);
		helper.setBlock(web, Blocks.COBWEB);
		helper.setBlock(bush.below(), Blocks.GRASS_BLOCK);
		helper.setBlock(bush, Blocks.SWEET_BERRY_BUSH);
		helper.setBlock(far, Blocks.COBWEB);
		ServerPlayer nine = player(helper, 9, new Vec3(1.5, 2, 1.5));
		ServerPlayer player = player(helper, 10, new Vec3(1.5, 2, 1.5));
		BlockPos webPos = helper.absolutePos(web);
		BlockPos bushPos = helper.absolutePos(bush);
		sent(player);
		sent(nine);
		helper.runAfterDelay(3, () -> {
			List<Object> sent = sent(player);
			helper.assertTrue(showed(sent, webPos, Blocks.STRUCTURE_VOID) && showed(sent, bushPos, Blocks.STRUCTURE_VOID), "both hidden");
			helper.assertValueEqual((int) sent.stream().filter(packet -> packet instanceof ClientboundAddEntityPacket add && add.getType() == EntityTypes.BLOCK_DISPLAY).count(), 2, "displays");
			helper.assertFalse(Surefooted.hides(player, helper.absolutePos(far)), "not one far away");
			helper.assertFalse(showed(sent(nine), webPos, Blocks.STRUCTURE_VOID), "nothing for others, or at rank IX");
			helper.assertBlockPresent(Blocks.COBWEB, web);
			// hitting the web brings the real one back to mine
			AttackBlockCallback.EVENT.invoker().interact(player, helper.getLevel(), InteractionHand.MAIN_HAND, webPos, Direction.UP);
			helper.runAfterDelay(6, () -> {
				helper.assertTrue(showed(sent(player), webPos, Blocks.COBWEB), "web back to mine");
				helper.assertTrue(Surefooted.hides(player, bushPos), "bush still hidden");
				helper.runAfterDelay(25, () -> {
					helper.assertTrue(Surefooted.hides(player, webPos), "hidden again once left alone");
					sent(player);
					player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
					helper.runAfterDelay(6, () -> {
						List<Object> after = sent(player);
						helper.assertTrue(showed(after, webPos, Blocks.COBWEB) && showed(after, bushPos, Blocks.SWEET_BERRY_BUSH), "both back without the boots");
						helper.assertValueEqual((int) after.stream().filter(packet -> packet instanceof ClientboundRemoveEntitiesPacket).mapToInt(
								packet -> ((ClientboundRemoveEntitiesPacket) packet).entityIds().size()).sum(), 2, "displays gone");
						helper.succeed();
					});
				});
			});
		});
	}

	@GameTest
	public void brokenWebsAreForgotten(GameTestHelper helper) {
		BlockPos web = new BlockPos(1, 2, 1);
		helper.setBlock(web, Blocks.COBWEB);
		ServerPlayer player = player(helper, 10, new Vec3(1.5, 2, 1.5));
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(Surefooted.hides(player, helper.absolutePos(web)), "hidden");
			helper.setBlock(web, Blocks.AIR);
			sent(player);
			helper.runAfterDelay(2, () -> {
				helper.assertFalse(Surefooted.hides(player, helper.absolutePos(web)), "forgotten");
				helper.assertFalse(showed(sent(player), helper.absolutePos(web), Blocks.COBWEB), "the broken web isn't sent back");
				helper.succeed();
			});
		});
	}
}
