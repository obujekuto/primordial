package obujekuto.primordial.player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TridentItem;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.ItemData;
import obujekuto.primordial.item.ItemEffects;

/**
 * Elytra flight and path speed. With {@code elytra_flight}, a working elytra lets its wearer fly like creative
 * mode at {@code elytra_flight_speed} (double-jump to start) instead of gliding, no faster when sprinting; flying wears it a point a second
 * (Unbreaking helps) and stops underwater. Flight is no safe perch: taking damage or attacking drops the flier out of
 * the air for {@code elytra_grounded_seconds}, gliding or falling, and bows, crossbows and tridents don't work in
 * flight. Creative and spectator flight stay vanilla. Walking on dirt paths adds {@code path_speed} to movement speed.
 */
public final class Travel {
	private static final Identifier PATH_SPEED = Primordial.id("path_speed");
	private static final float VANILLA_FLYING_SPEED = 0.05f;
	/** Game time until which a player who was hit or attacked in flight can't fly. */
	private static final Map<UUID, Long> GROUNDED_UNTIL = new HashMap<>();

	private Travel() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				tick(player);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> GROUNDED_UNTIL.clear());
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			if (victim instanceof ServerPlayer player && damageTaken > 0) {
				ground(player);
			}
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				ground(serverPlayer);
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, level, hand) -> {
			Item item = player.getItemInHand(hand).getItem();
			boolean ranged = item instanceof BowItem || item instanceof CrossbowItem || item instanceof TridentItem;
			return ranged && elytraFlier(player) && player.getAbilities().flying ? InteractionResult.FAIL : InteractionResult.PASS;
		});
	}

	/** Takes an elytra flier out of the air for a while. */
	private static void ground(ServerPlayer player) {
		if (elytraFlier(player) && player.getAbilities().flying) {
			GROUNDED_UNTIL.put(player.getUUID(), player.level().getGameTime() + Math.round(PrimordialConfig.get().player().elytraGroundedSeconds() * 20
					* (1 - ItemEffects.value(player.getItemBySlot(EquipmentSlot.CHEST), "buoyant"))));
			Abilities abilities = player.getAbilities();
			abilities.flying = false;
			abilities.mayfly = false;
			player.onUpdateAbilities();
		}
	}

	public static void tick(ServerPlayer player) {
		if (PrimordialConfig.get().player().elytraFlight() && !player.isCreative() && !player.isSpectator()) {
			fly(player);
		} else if (player.getAbilities().getFlyingSpeed() != VANILLA_FLYING_SPEED) {
			// left over from elytra flight, and saved with the player
			player.getAbilities().setFlyingSpeed(VANILLA_FLYING_SPEED);
			player.onUpdateAbilities();
		}
		walkOnPaths(player);
	}

	/** True when the player may fly only because of a working elytra. */
	public static boolean elytraFlier(Player player) {
		if (!PrimordialConfig.get().player().elytraFlight() || player.isCreative() || player.isSpectator()) {
			return false;
		}
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		return chest.is(Items.ELYTRA) && chest.getDamageValue() < chest.getMaxDamage() - 1
				&& !ItemData.get(chest).map(ItemData::broken).orElse(false);
	}

	private static void fly(ServerPlayer player) {
		Abilities abilities = player.getAbilities();
		boolean changed = false;
		boolean grounded = GROUNDED_UNTIL.getOrDefault(player.getUUID(), Long.MIN_VALUE) > player.level().getGameTime();
		if (player.isFallFlying() && !grounded) {
			player.stopFallFlying();
		}
		if (grounded) {
			return;
		}
		if (elytraFlier(player)) {
			float speed = (float) PrimordialConfig.get().player().elytraFlightSpeed();
			if (abilities.flying && player.isSprinting()) {
				// the client decides when it sprints, and doubles its flying speed then
				speed /= 2;
			}
			if (!abilities.mayfly || abilities.getFlyingSpeed() != speed) {
				abilities.mayfly = true;
				abilities.setFlyingSpeed(speed);
				changed = true;
			}
			if (abilities.flying && player.isUnderWater()) {
				abilities.flying = false;
				changed = true;
			}
			if (abilities.flying) {
				player.fallDistance = 0;
				if (player.tickCount % 20 == 0) {
					player.getItemBySlot(EquipmentSlot.CHEST).hurtAndBreak(1, player, EquipmentSlot.CHEST);
				}
			}
		} else if (abilities.mayfly || abilities.getFlyingSpeed() != VANILLA_FLYING_SPEED) {
			abilities.mayfly = false;
			abilities.flying = false;
			abilities.setFlyingSpeed(VANILLA_FLYING_SPEED);
			changed = true;
		}
		if (changed) {
			player.onUpdateAbilities();
		}
	}

	private static void walkOnPaths(ServerPlayer player) {
		if (!player.onGround()) {
			return;
		}
		AttributeInstance movement = player.getAttribute(Attributes.MOVEMENT_SPEED);
		boolean onPath = player.level().getBlockState(player.blockPosition()).is(Blocks.DIRT_PATH)
				|| player.level().getBlockState(player.blockPosition().below()).is(Blocks.DIRT_PATH);
		double speed = PrimordialConfig.get().player().pathSpeed();
		if (onPath && speed > 0 && !movement.hasModifier(PATH_SPEED)) {
			movement.addTransientModifier(new AttributeModifier(PATH_SPEED, speed, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		} else if (!onPath && movement.hasModifier(PATH_SPEED)) {
			movement.removeModifier(PATH_SPEED);
		}
	}
}
