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
import obujekuto.primordial.mob.Danger;

/**
 * Each player's own sidebar, sent straight to them as scoreboard packets so nobody sees anyone else's values
 * and the server's real scoreboard is untouched. This class owns every sidebar packet.
 * The title's color and the first line show how dangerous the player's spot is.
 * Systems add lines with {@link #addLine}; a line whose value is empty is left out. Long text belongs in the
 * label: vanilla clients size the sidebar by its labels, so a long value runs off the screen edge.
 */
public final class Sidebar {
	private static final String OBJECTIVE = "primordial_hud";

	/** What one line shows: label on the left, value on the right. */
	public record Entry(Component label, Component value) {
	}

	private record Line(String id, Function<ServerPlayer, Optional<Entry>> entry) {
	}

	private static final List<Line> LINES = new ArrayList<>();
	/** Per shown sidebar: the value last sent for each line id. */
	private static final Map<UUID, Map<String, Entry>> SENT = new HashMap<>();

	/** Per shown sidebar: the title color last sent. */
	private static final Map<UUID, Integer> SENT_COLOR = new HashMap<>();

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
		addLine("danger", Component.literal("Danger"), player -> {
			if (!PrimordialConfig.get().systems().danger()) {
				return Optional.empty();
			}
			double danger = Danger.at(player.level(), player.blockPosition());
			return Optional.of(Component.literal(Math.round(danger * 100) + "%").withColor(dangerColor(danger)));
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> refresh(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SENT.remove(handler.player.getUUID());
			SENT_COLOR.remove(handler.player.getUUID());
		});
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
			player.connection.send(new ClientboundSetObjectivePacket(objective(0), ClientboundSetObjectivePacket.METHOD_REMOVE));
		}
		if (!isShown(player)) {
			return;
		}
		int color = titleColor(player);
		Objective objective = objective(color);
		player.connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD));
		player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective));
		SENT_COLOR.put(player.getUUID(), color);
		SENT.put(player.getUUID(), new HashMap<>());
		update(player);
	}

	private static Objective objective(int titleColor) {
		return new Objective(new Scoreboard(), OBJECTIVE, ObjectiveCriteria.DUMMY,
				Component.literal("Primordial").withStyle(style -> style.withColor(titleColor).withBold(true)),
				ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
	}

	/** Gold with danger off. */
	private static int titleColor(ServerPlayer player) {
		return PrimordialConfig.get().systems().danger() ? dangerColor(Danger.at(player.level(), player.blockPosition()))
				: 0xFFAA00;
	}

	/** Vanilla's green where it's safe through yellow to its red at full danger, in steps of 5%. */
	public static int dangerColor(double danger) {
		double step = Math.round(danger * 20) / 20.0;
		int red = 0x55 + (int) (0xAA * Math.min(1, 2 * step));
		int green = 0x55 + (int) (0xAA * Math.min(1, 2 * (1 - step)));
		return red << 16 | green << 8 | 0x55;
	}

	/** Sends the title when its color changed, and the lines whose value did. */
	private static void update(ServerPlayer player) {
		Map<String, Entry> sent = SENT.get(player.getUUID());
		if (sent == null) {
			return;
		}
		int color = titleColor(player);
		if (SENT_COLOR.put(player.getUUID(), color) != color) {
			player.connection.send(new ClientboundSetObjectivePacket(objective(color), ClientboundSetObjectivePacket.METHOD_CHANGE));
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
