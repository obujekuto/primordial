package obujekuto.primordial.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.chat.numbers.FixedFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import obujekuto.primordial.core.config.PrimordialConfig;
import obujekuto.primordial.core.data.PlayerData;
import obujekuto.primordial.core.data.PrimordialData;

/**
 * Each player's own sidebar, sent straight to them as scoreboard packets so nobody sees anyone else's values
 * and the server's real scoreboard is untouched. This class owns every sidebar packet.
 * Systems add lines with {@link #addLine}; a line whose value is empty is left out. Long text belongs in the
 * label: vanilla clients size the sidebar by its labels, so a long value runs off the screen edge.
 */
public final class Sidebar {
	private static final String OBJECTIVE = "primordial_hud";
	private static final Objective PACKET_OBJECTIVE = new Objective(new Scoreboard(), OBJECTIVE, ObjectiveCriteria.DUMMY,
			Component.literal("Primordial").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
			ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);

	/** What one line shows: label on the left, value on the right. */
	public record Entry(Component label, Component value) {
	}

	private record Line(String id, Function<ServerPlayer, Optional<Entry>> entry) {
	}

	private static final List<Line> LINES = new ArrayList<>();
	/** Per shown sidebar: the value last sent for each line id. */
	private static final Map<UUID, Map<String, Entry>> SENT = new HashMap<>();

	private Sidebar() {
	}

	/** Adds a line with a fixed label below the existing ones. Call during mod init. */
	public static void addLine(String id, Component label, Function<ServerPlayer, Optional<Component>> value) {
		addLine(id, player -> value.apply(player).map(v -> new Entry(label, v)));
	}

	/** Adds a line whose label changes too. Call during mod init. */
	public static void addLine(String id, Function<ServerPlayer, Optional<Entry>> entry) {
		LINES.add(new Line(id, entry));
	}

	public static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> refresh(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SENT.remove(handler.player.getUUID()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> refresh(newPlayer));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> refresh(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 == 0) {
				server.getPlayerList().getPlayers().forEach(Sidebar::update);
			}
		});
	}

	public static boolean isShown(ServerPlayer player) {
		PlayerData data = player.getAttachedOrCreate(PrimordialData.PLAYER);
		return data.sidebar().orElse(PrimordialConfig.get().hud().sidebarDefault());
	}

	public static void setShown(ServerPlayer player, boolean shown) {
		player.setAttached(PrimordialData.PLAYER, player.getAttachedOrCreate(PrimordialData.PLAYER).withSidebar(shown));
		refresh(player);
	}

	/** Sends the whole sidebar again, or removes it when hidden. */
	public static void refresh(ServerPlayer player) {
		if (SENT.remove(player.getUUID()) != null) {
			player.connection.send(new ClientboundSetObjectivePacket(PACKET_OBJECTIVE, ClientboundSetObjectivePacket.METHOD_REMOVE));
		}
		if (!isShown(player)) {
			return;
		}
		player.connection.send(new ClientboundSetObjectivePacket(PACKET_OBJECTIVE, ClientboundSetObjectivePacket.METHOD_ADD));
		player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, PACKET_OBJECTIVE));
		SENT.put(player.getUUID(), new HashMap<>());
		update(player);
	}

	/** Sends only the lines whose value changed. */
	private static void update(ServerPlayer player) {
		Map<String, Entry> sent = SENT.get(player.getUUID());
		if (sent == null) {
			return;
		}
		for (int i = 0; i < LINES.size(); i++) {
			Line line = LINES.get(i);
			Optional<Entry> entry = line.entry().apply(player);
			if (entry.equals(Optional.ofNullable(sent.get(line.id())))) {
				continue;
			}
			if (entry.isEmpty()) {
				sent.remove(line.id());
				player.connection.send(new ClientboundResetScorePacket(line.id(), OBJECTIVE));
			} else {
				sent.put(line.id(), entry.get());
				player.connection.send(new ClientboundSetScorePacket(line.id(), OBJECTIVE, LINES.size() - i,
						Optional.of(entry.get().label()), Optional.of(new FixedFormat(entry.get().value()))));
			}
		}
	}
}
