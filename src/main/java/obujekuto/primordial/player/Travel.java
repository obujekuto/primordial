package obujekuto.primordial.player;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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

/**
 * Elytra flight and path speed. With {@code elytra_flight}, a working elytra lets its wearer fly like creative
 * mode at {@code elytra_flight_speed} (double-jump to start) instead of gliding; flying wears it a point a second and
 * stops underwater. Walking on dirt paths adds {@code path_speed} to movement speed.
 */
public final class Travel {
	private static final Identifier PATH_SPEED = Primordial.id("path_speed");
	private static final float VANILLA_FLYING_SPEED = 0.05f;

	private Travel() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				tick(player);
			}
		});
	}

	public static void tick(ServerPlayer player) {
		if (PrimordialConfig.get().player().elytraFlight() && !player.isCreative() && !player.isSpectator()) {
			fly(player);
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
		if (player.isFallFlying()) {
			player.stopFallFlying();
		}
		if (elytraFlier(player)) {
			float speed = (float) PrimordialConfig.get().player().elytraFlightSpeed();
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
				player.setSprinting(false);
				player.fallDistance = 0;
				ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
				if (player.tickCount % 20 == 0) {
					chest.setDamageValue(chest.getDamageValue() + 1);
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
