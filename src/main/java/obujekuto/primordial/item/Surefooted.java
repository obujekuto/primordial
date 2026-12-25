package obujekuto.primordial.item;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.mixin.item.BlockDisplayInvoker;

/**
 * Surefooted boots: ground that slides or slows does so less by rank, and not at all at a value of 1. The client moves
 * the player, so everything here works through what a vanilla client takes from the server:
 * <ul>
 * <li>soul sand and honey: the movement efficiency attribute ({@link ItemModifiers});
 * <li>ice and slime: the friction attribute, and on slime more speed against its drag;
 * <li>cobwebs and berry bushes, only at a value of 1: near the player, their client gets an empty block with a block
 * display of the real one in its place. The world and other players never see a change.
 * </ul>
 * All of it lets go or starts as early as the player's ping needs, by where they are heading.
 */
public final class Surefooted {
	private static final Identifier GRIP = Primordial.id("surefooted_grip");
	private static final Identifier SLIME_SPEED = Primordial.id("surefooted_slime");
	/** Friction of most blocks; ice has 0.98 and slime 0.8. */
	private static final double ORDINARY_FRICTION = 0.6f;
	private static final double SLIME_FRICTION = 0.8f;
	/** What the client keeps of a walker's momentum each tick: in the air drag every block has, and on slime. */
	private static final double DRAG = 0.91;
	private static final double SLIME_DRAG = 0.4157;
	/** How long a display outlasts the block's return, so the client has redrawn the block by then. */
	private static final int FADE_TICKS = 3;
	/** How long a block the player swings at stays real, so it can be mined. */
	private static final int REVEAL_TICKS = 20;

	private static final class Hidden {
		final BlockState state;
		final int display;
		/** Game time the display goes, once the block is back; -1 while it is hidden. */
		long fadesAt = -1;

		Hidden(BlockState state, int display) {
			this.state = state;
			this.display = display;
		}
	}

	private static final class View {
		final ServerLevel level;
		final Map<BlockPos, Hidden> hidden = new HashMap<>();
		/** Blocks to leave real, and until when. */
		final Map<BlockPos, Long> revealed = new HashMap<>();
		/** The game sent the client real blocks around a click, so the hidden ones have to be sent again. */
		boolean stale;

		View(ServerLevel level) {
			this.level = level;
		}
	}

	private static final Map<Player, View> VIEWS = new WeakHashMap<>();

	private Surefooted() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Surefooted::tick));
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (hides(player, pos)) {
				VIEWS.get(player).revealed.put(pos.immutable(), level.getGameTime() + REVEAL_TICKS);
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (VIEWS.get(player) instanceof View view) {
				view.stale = true;
			}
			return InteractionResult.PASS;
		});
	}

	/** The boots' value: the share of every slowdown they take away. */
	public static double value(Player player) {
		return ItemEffects.value(player.getItemBySlot(EquipmentSlot.FEET), "surefooted");
	}

	/** Whether a block that holds players back, a cobweb or berry bush, doesn't hold this one. */
	public static boolean frees(Player player, BlockState state) {
		return (state.is(Blocks.COBWEB) || state.is(Blocks.SWEET_BERRY_BUSH)) && value(player) >= 1;
	}

	/** Whether the player's client is shown an empty block here in place of a cobweb or berry bush. */
	public static boolean hides(Player player, BlockPos pos) {
		View view = VIEWS.get(player);
		return view != null && view.hidden.get(pos) instanceof Hidden hidden && hidden.fadesAt < 0;
	}

	private static void tick(ServerPlayer player) {
		double value = player.isAlive() ? value(player) : 0;
		// where the player will be once the client has heard of this tick
		Vec3 ahead = player.getKnownMovement().scale(2 + player.connection.latency() / 50.0);
		walk(player, value, ahead);
		if (value >= 1 || VIEWS.containsKey(player)) {
			hide(player, value >= 1, ahead);
		}
	}

	/** Ice and slime. Off them the same attributes would make ground sticky or the player fast, so the block ahead counts too. */
	private static void walk(ServerPlayer player, double value, Vec3 ahead) {
		double grip = 0;
		double speed = 0;
		if (value > 0) {
			BlockPos below = player.getBlockPosBelowThatAffectsMyMovement();
			BlockState here = ground(player.level(), below);
			BlockState next = ground(player.level(), BlockPos.containing(player.getX() + ahead.x, below.getY(), player.getZ() + ahead.z));
			if (next.isAir()) {
				next = here;
			}
			grip = Math.min(grip(here, value), grip(next, value));
			// slime doesn't slow a sneaking player
			speed = here.is(Blocks.SLIME_BLOCK) && next.is(Blocks.SLIME_BLOCK) && !player.isSteppingCarefully() ? slimeSpeed(value) : 0;
		}
		set(player.getAttribute(Attributes.FRICTION_MODIFIER), GRIP, grip, Operation.ADD_VALUE);
		AttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (set(movement, SLIME_SPEED, speed, Operation.ADD_MULTIPLIED_TOTAL)) {
			// the client zooms out by speed over walking speed, so raising both keeps the view still
			Abilities abilities = new Abilities();
			abilities.apply(player.getAbilities().pack());
			abilities.setWalkingSpeed((float) (abilities.getWalkingSpeed() * (1 + speed)));
			player.connection.send(new ClientboundBundlePacket(List.of(new ClientboundUpdateAttributesPacket(player.getId(), List.of(movement)),
					new ClientboundPlayerAbilitiesPacket(abilities))));
		}
	}

	/** Sets or, at 0, removes the modifier. True when that changed something. */
	private static boolean set(AttributeInstance attribute, Identifier id, double amount, Operation operation) {
		AttributeModifier current = attribute.getModifier(id);
		if (amount == (current == null ? 0 : current.amount())) {
			return false;
		}
		if (amount == 0) {
			attribute.removeModifier(id);
		} else {
			attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
		}
		return true;
	}

	/** The block at the position or up to two below it, so a jump keeps its grip. Air when there is none. */
	private static BlockState ground(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		for (int down = 1; down <= 2 && state.isAir(); down++) {
			state = level.getBlockState(pos.below(down));
		}
		return state;
	}

	/** What to add to the friction attribute to move the block's friction by the share towards ordinary ground's. */
	public static double grip(BlockState state, double share) {
		double friction = state.getBlock().getFriction();
		return friction <= ORDINARY_FRICTION ? 0 : (friction - ORDINARY_FRICTION) * share / (1 - friction);
	}

	/** The extra speed that, with the grip of the same share, takes that share off slime's slowdown. */
	public static double slimeSpeed(double share) {
		double ordinary = pace(ORDINARY_FRICTION, 1);
		double slime = pace(SLIME_FRICTION, SLIME_DRAG);
		double gripped = pace(SLIME_FRICTION + (ORDINARY_FRICTION - SLIME_FRICTION) * share, SLIME_DRAG);
		return (slime + (ordinary - slime) * share) / gripped - 1;
	}

	/** Steady walking pace, in multiples of the speed attribute: vanilla's push at this friction against what each tick keeps. */
	private static double pace(double friction, double kept) {
		return Math.pow(ORDINARY_FRICTION / friction, 3) / (1 - friction * DRAG * kept);
	}

	/** Cobwebs and berry bushes: hides those the player touches or is about to, and brings back the others. */
	private static void hide(ServerPlayer player, boolean works, Vec3 ahead) {
		View view = VIEWS.get(player);
		if (view == null || view.level != player.level()) {
			// a client that changed dimension has forgotten the old one
			VIEWS.put(player, view = new View(player.level()));
		}
		ServerLevel level = view.level;
		long now = level.getGameTime();
		Set<BlockPos> near = new HashSet<>();
		if (works) {
			AABB reach = player.getBoundingBox().expandTowards(ahead).inflate(0.5);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(reach.getMinPosition()), BlockPos.containing(reach.getMaxPosition()))) {
				if (frees(player, level.getBlockState(pos))) {
					near.add(pos.immutable());
				}
			}
		}
		if (player.getCurrentSwing() != null) {
			view.revealed.replaceAll((pos, until) -> now + REVEAL_TICKS);
		}
		view.revealed.values().removeIf(until -> until <= now);
		near.removeAll(view.revealed.keySet());

		for (var entries = view.hidden.entrySet().iterator(); entries.hasNext();) {
			var entry = entries.next();
			BlockPos pos = entry.getKey();
			Hidden hidden = entry.getValue();
			if (level.getBlockState(pos) != hidden.state) {
				// broken, picked or grown: the client hears of it from the game, maybe only next tick
				view.revealed.put(pos, now + 2);
				near.remove(pos);
				hidden.fadesAt = now;
			} else if (hidden.fadesAt < 0 && !near.contains(pos)) {
				player.connection.send(new ClientboundBlockUpdatePacket(pos, hidden.state));
				hidden.fadesAt = player.isAlive() ? now + FADE_TICKS : now;
			}
			if (hidden.fadesAt >= 0 && hidden.fadesAt <= now) {
				player.connection.send(new ClientboundRemoveEntitiesPacket(hidden.display));
				entries.remove();
			}
		}
		for (BlockPos pos : near) {
			Hidden hidden = view.hidden.get(pos);
			if (hidden == null) {
				BlockState state = level.getBlockState(pos);
				var display = EntityTypes.BLOCK_DISPLAY.create(level, EntitySpawnReason.LOAD);
				((BlockDisplayInvoker) display).primordial$setBlockState(state);
				// structure void: nothing to see or bump into, but unlike air it can still be clicked
				player.connection.send(new ClientboundBundlePacket(List.of(new ClientboundAddEntityPacket(display, 0, pos),
						new ClientboundSetEntityDataPacket(display.getId(), display.getEntityData().getNonDefaultValues()),
						new ClientboundBlockUpdatePacket(pos, Blocks.STRUCTURE_VOID.defaultBlockState()))));
				view.hidden.put(pos, new Hidden(state, display.getId()));
			} else if (hidden.fadesAt >= 0 || view.stale) {
				hidden.fadesAt = -1;
				player.connection.send(new ClientboundBlockUpdatePacket(pos, Blocks.STRUCTURE_VOID.defaultBlockState()));
			}
		}
		view.stale = false;
		if (!works && view.hidden.isEmpty()) {
			VIEWS.remove(player);
		}
	}
}
