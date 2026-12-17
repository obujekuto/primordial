package obujekuto.primordial.mob;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import obujekuto.primordial.Primordial;
import obujekuto.primordial.core.config.PrimordialConfig;

/**
 * Stun: a stunned mob's AI stops (see {@code MobMixin}); a stunned player can't move, jump, attack, mine or use items.
 * A vanilla client still turns the camera and swings, so player stuns are shorter. After a stun, players and mobs
 * can't be stunned again for a while, so stuns can't be chained. Bosses and Unstoppable mobs can't be stunned.
 * Stuns run on game time, so they pause while the tick rate is frozen; the player hold is never saved.
 */
public final class Stun {
	private static final AttributeModifier FROZEN = new AttributeModifier(Primordial.id("stun"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	/** Game time each stun ends, and when the target can be stunned again. */
	private static final Map<LivingEntity, Long> UNTIL = new WeakHashMap<>();
	private static final Map<LivingEntity, Long> IMMUNE_UNTIL = new WeakHashMap<>();

	private Stun() {
	}

	public static boolean stunned(LivingEntity entity) {
		return UNTIL.getOrDefault(entity, Long.MIN_VALUE) > entity.level().getGameTime();
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> stunned(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> stunned(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseItemCallback.EVENT.register((player, level, hand) -> stunned(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> stunned(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> stunned(player) ? InteractionResult.FAIL : InteractionResult.PASS);
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (stunned(player)) {
					particles(player);
				} else {
					release(player);
				}
			}
		});
	}

	/** Stuns the target unless it's immune; true when it took. */
	public static boolean apply(LivingEntity target) {
		if (!(target.level() instanceof ServerLevel level) || target.typeHolder().is(ConventionalEntityTypeTags.BOSSES)
				|| MobModifiers.has(target, "unstoppable")) {
			return false;
		}
		long now = level.getGameTime();
		var config = PrimordialConfig.get().levels();
		if (target instanceof Player player) {
			if (IMMUNE_UNTIL.getOrDefault(player, Long.MIN_VALUE) > now || player.isCreative() || player.isSpectator()) {
				return false;
			}
			int ticks = (int) Math.round(config.playerStunSeconds() * 20);
			UNTIL.put(player, now + ticks);
			IMMUNE_UNTIL.put(player, now + ticks + Math.round(config.stunImmunitySeconds() * 20));
			hold(player, Attributes.MOVEMENT_SPEED);
			hold(player, Attributes.JUMP_STRENGTH);
			hold(player, Attributes.BLOCK_BREAK_SPEED);
			if (player instanceof ServerPlayer serverPlayer) {
				obujekuto.primordial.player.Tips.actionBar(serverPlayer, Component.literal("STUNNED").withStyle(ChatFormatting.YELLOW));
			}
		} else {
			if (IMMUNE_UNTIL.getOrDefault(target, Long.MIN_VALUE) > now) {
				return false;
			}
			long ticks = Math.round(config.stunSeconds() * 20);
			UNTIL.put(target, now + ticks);
			IMMUNE_UNTIL.put(target, now + ticks + Math.round(config.mobStunImmunitySeconds() * 20));
			if (target instanceof Mob mob) {
				mob.getNavigation().stop();
			}
		}
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_LAND, target.getSoundSource(), 0.4f, 1.6f);
		return true;
	}

	/** A few stars circling the stunned head; from the mob's tick, and each tick for players. */
	public static void particles(LivingEntity mob) {
		if (mob.level() instanceof ServerLevel level && mob.tickCount % 4 == 0) {
			double angle = mob.tickCount * 0.6;
			level.sendParticles(ParticleTypes.ENCHANTED_HIT, mob.getX() + Math.cos(angle) * 0.4, mob.getY() + mob.getBbHeight() + 0.3,
					mob.getZ() + Math.sin(angle) * 0.4, 1, 0, 0, 0, 0);
		}
	}

	private static void hold(Player player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance != null) {
			instance.removeModifier(FROZEN.id());
			instance.addTransientModifier(FROZEN);
		}
	}

	private static void release(Player player) {
		for (var attribute : java.util.List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.BLOCK_BREAK_SPEED)) {
			AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null && instance.hasModifier(FROZEN.id())) {
				instance.removeModifier(FROZEN.id());
			}
		}
	}
}
