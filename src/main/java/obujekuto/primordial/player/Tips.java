package obujekuto.primordial.player;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.MobData;
import obujekuto.primordial.rarity.ModifierDefinition;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;

/** Hints shown to a player once: in gray chat once ever, or on the action bar once a session. */
public final class Tips {
	private static final Set<String> SHOWN_THIS_SESSION = new HashSet<>();

	private Tips() {
	}

	public static void register() {
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			String prefix = handler.player.getUUID() + "/";
			SHOWN_THIS_SESSION.removeIf(key -> key.startsWith(prefix));
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SHOWN_THIS_SESSION.clear());
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> once(handler.player, "welcome",
				Component.literal("Welcome to Primordial. Your XP level is your health and decides which gear you can use. The advancements (L) show the way.")));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer serverPlayer && level.getBlockState(hit.getBlockPos()).is(Blocks.ENCHANTING_TABLE)) {
				once(serverPlayer, "enchanting", Component.literal("Enchanting costs Lapis, never levels."));
			}
			return InteractionResult.PASS;
		});
		// the first fight with each mob modifier says what it does
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
			ServerPlayer player = victim instanceof ServerPlayer hurt ? hurt : source.getEntity() instanceof ServerPlayer attacker ? attacker : null;
			LivingEntity mob = player == victim ? (source.getEntity() instanceof LivingEntity living ? living : null) : victim;
			MobData data = mob == null ? null : mob.getAttached(PrimordialData.MOB);
			if (player == null || data == null) {
				return;
			}
			for (var roll : data.modifiers()) {
				ModifierDefinition modifier = PrimordialConfig.get().mobModifiers().get(roll.id());
				if (modifier != null) {
					once(player, "mob_modifier/" + roll.id(), Component.literal(modifier.name() + ": " + modifier.description()));
				}
			}
		});
	}

	/** Gray chat the first time ever for this player and key. */
	public static void once(ServerPlayer player, String key, Component message) {
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		if (!data.seen().contains(key)) {
			player.setAttached(PrimordialData.PLAYER, data.withSeen(key));
			player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GRAY));
		}
	}

	/** Action bar, the first time this session for this player and key. */
	public static void oncePerSession(ServerPlayer player, String key, Component message) {
		if (SHOWN_THIS_SESSION.add(player.getUUID() + "/" + key)) {
			player.sendOverlayMessage(message);
		}
	}

	/** Action bar, each time. */
	public static void actionBar(ServerPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}
}
