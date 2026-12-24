package de.militarymod.world;

import de.militarymod.network.MapPayloads;
import de.militarymod.team.Teams;
import de.militarymod.unit.Units;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The server side of the map: what is where around the player, who holds it, and where the player's units are. */
public final class TerritoryMap {
	/** The map reaches this far from where the player opened it, in every direction. */
	private static final int RADIUS = 4608;
	/** Blocks between two samples of the ground picture. */
	private static final int STEP = 48;

	/** What a player's open map covers; {@code structures} is null while they are still being looked for. */
	private static final class View {
		final int x;
		final int z;
		@Nullable List<Territory.Place> structures;

		View(int x, int z) {
			this.x = x;
			this.z = z;
		}
	}

	private static final Map<UUID, View> VIEWS = new HashMap<>();

	private TerritoryMap() {}

	public static void init() {
		ServerPlayNetworking.registerGlobalReceiver(MapPayloads.Act.TYPE, (payload, context) -> handle(context.player(), payload));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> VIEWS.clear());
	}

	private static void handle(ServerPlayer player, MapPayloads.Act act) {
		MapPayloads.Action[] actions = MapPayloads.Action.values();
		if (act.action() < 0 || act.action() >= actions.length || !player.isAlive()) {
			return;
		}
		ServerLevel level = player.level();
		if (level.dimension() != Level.OVERWORLD) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.map_overworld").withStyle(ChatFormatting.RED));
			return;
		}
		MapPayloads.Action action = actions[act.action()];
		if (action == MapPayloads.Action.OPEN) {
			open(player, level);
			return;
		}
		View view = VIEWS.get(player.getUUID());
		if (view == null) {
			return;
		}
		if ((action == MapPayloads.Action.SEND || action == MapPayloads.Action.STATION) && !player.isSpectator()) {
			command(player, level, view, action, act);
		}
		send(player, level, view);
	}

	private static void command(ServerPlayer player, ServerLevel level, View view, MapPayloads.Action action, MapPayloads.Act act) {
		Optional<Territory.Place> place = places(level, view).stream().filter(p -> p.id().equals(act.place())).findFirst();
		if (place.isEmpty() || act.unit().isEmpty()) {
			return;
		}
		boolean mine = Territory.holder(level.getServer(), place.get()).heldBy(Teams.of(player));
		if (action == MapPayloads.Action.SEND) {
			Units.sendTo(player, act.unit().get(), place.get().post(), !mine);
		} else if (mine) {
			Units.station(player, act.unit().get(), place.get().post());
		}
	}

	private static void open(ServerPlayer player, ServerLevel level) {
		View view = new View(player.getBlockX(), player.getBlockZ());
		VIEWS.put(player.getUUID(), view);
		// the cities and bases are known at once; the ground picture and the outposts take a moment
		send(player, level, view);
		WorldLayout layout = CityWatcher.layout(level);
		CompletableFuture<MapPayloads.Ground> ground = CompletableFuture.supplyAsync(() -> ground(layout, view.x, view.z),
			Util.backgroundExecutor());
		CompletableFuture<List<Territory.Place>> structures = StructurePlaces.around(level, view.x, view.z, RADIUS);
		ground.thenAcceptAsync(picture -> {
			if (VIEWS.get(player.getUUID()) == view && ServerPlayNetworking.canSend(player, MapPayloads.Ground.TYPE)) {
				ServerPlayNetworking.send(player, picture);
			}
		}, level.getServer());
		structures.thenAcceptAsync(found -> {
			view.structures = found;
			if (VIEWS.get(player.getUUID()) == view) {
				send(player, level, view);
			}
		}, level.getServer());
	}

	private static List<Territory.Place> places(ServerLevel level, View view) {
		List<Territory.Place> places = new ArrayList<>();
		WorldLayout layout = CityWatcher.layout(level);
		if (layout != null) {
			places.addAll(Territory.mapPlaces(layout, view.x, view.z, RADIUS));
		}
		if (view.structures != null) {
			places.addAll(view.structures);
		}
		places.removeIf(p -> Math.abs(p.x() - view.x) > RADIUS || Math.abs(p.z() - view.z) > RADIUS);
		return places;
	}

	private static void send(ServerPlayer player, ServerLevel level, View view) {
		if (!ServerPlayNetworking.canSend(player, MapPayloads.State.TYPE)) {
			return;
		}
		List<MapPayloads.Place> places = new ArrayList<>();
		for (Territory.Place p : places(level, view)) {
			Territory.Holder holder = Territory.holder(level.getServer(), p);
			int owner = holder.team() != null ? holder.team().ordinal() : holder.taken() ? MapPayloads.YOU : MapPayloads.NOBODY;
			places.add(new MapPayloads.Place(p.id(), p.kind().ordinal(), p.name(), p.x(), p.z(), p.area()[0], p.area()[1], p.area()[2],
				p.area()[3], owner, holder.heldBy(Teams.of(player)), holder.taken()));
		}
		List<MapPayloads.Unit> units = Units.markers(player, level).stream()
			.map(m -> new MapPayloads.Unit(m.id(), m.name(), m.order(), m.alive(), Optional.ofNullable(m.at()),
				Optional.ofNullable(m.home()), Optional.ofNullable(m.target())))
			.toList();
		ServerPlayNetworking.send(player, new MapPayloads.State(places, units, view.structures == null));
	}

	/** Land, water and highways; other kinds of world than the Militärwelt have no picture of their own. */
	private static MapPayloads.Ground ground(@Nullable WorldLayout layout, int x, int z) {
		int size = 2 * RADIUS / STEP;
		byte[] samples = new byte[size * size];
		List<MapPayloads.Road> roads = new ArrayList<>();
		if (layout != null) {
			for (int row = 0; row < size; row++) {
				int wz = z - RADIUS + row * STEP + STEP / 2;
				for (int col = 0; col < size; col++) {
					int wx = x - RADIUS + col * STEP + STEP / 2;
					double land = layout.land(wx, wz);
					samples[row * size + col] = land < 0.0 ? layout.depth(wx, wz) > 8 ? MapPayloads.DEEP : MapPayloads.WATER
						: layout.beach(wx, wz) ? MapPayloads.BEACH : (byte) (MapPayloads.LAND + layout.countryside(wx, wz).ordinal());
				}
			}
			for (WorldLayout.Road road : layout.roadsNear(x - RADIUS, z - RADIUS, x + RADIUS, z + RADIUS, 0)) {
				roads.add(new MapPayloads.Road(road.x0(), road.z0(), road.x1(), road.z1()));
			}
		}
		return new MapPayloads.Ground(x, z, STEP, size, samples, roads);
	}
}
