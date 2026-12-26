package de.militarymod.army;

import de.militarymod.economy.Economy;
import de.militarymod.network.ArmyPayloads;
import de.militarymod.team.Team;
import de.militarymod.world.MilitaryWorld;
import de.militarymod.world.Territory;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Keeps the display of every general in the Militärwelt up to date and suggests where to strike next. */
final class ArmyReport {
	/** Ticks between two looks at whether something has changed. */
	private static final int INTERVAL = 40;
	/** How far away a suggested target may be. */
	private static final int RADIUS = 2500;

	private static final Map<UUID, ArmyPayloads.State> SENT = new HashMap<>();

	private ArmyReport() {}

	static void init() {
		ArmyPayloads.register();
		ServerTickEvents.END_SERVER_TICK.register(ArmyReport::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SENT.remove(handler.getPlayer().getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> SENT.clear());
	}

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % INTERVAL != 0 || !MilitaryWorld.active(server)) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.level().dimension() != Level.OVERWORLD) {
				continue;
			}
			ArmyPayloads.State state = state(player);
			if (!state.equals(SENT.put(player.getUUID(), state))) {
				ServerPlayNetworking.send(player, state);
			}
		}
	}

	private static ArmyPayloads.State state(ServerPlayer player) {
		Team team = Economy.account(player);
		Army.Standing standing = Army.standing(player.level().getServer(), team);
		GeneralRank rank = standing.rank();
		GeneralRank next = rank.next();
		Territory.Place target = target(player, team, standing);
		return new ArmyPayloads.State(rank.title(), next == null ? Component.empty() : next.title(),
			next == null ? 0 : next.places() - standing.places(), standing.places(), Army.fielded(player),
			Army.limited(player) ? standing.capacity() : 0, target == null ? Component.empty() : name(target),
			// where to stand to take it
			target == null ? 0 : target.post().getX(), target == null ? 0 : target.post().getZ(), target == null ? -1 : difficulty(target));
	}

	private static Component name(Territory.Place place) {
		return Component.translatable("message.militarymod.place_title",
			Component.translatable("place.militarymod." + place.kind().key()), place.name());
	}

	/** 0 for a place nobody guards, else 1 (a few soldiers) to 4 (a whole metropolis). */
	private static int difficulty(Territory.Place place) {
		if (place.side() == null) {
			return 0;
		}
		return switch (place.kind()) {
			case TOWN, ISLAND, OUTPOST -> 1;
			case CITY, FORT, AIRPORT, HARBOR -> 2;
			case BASE, AIRBASE, NAVY -> 3;
			case METROPOLIS -> 4;
		};
	}

	/**
	 * The nearest place the team does not hold that the army is ready for; if there is none of those, simply the nearest one.
	 */
	private static Territory.@Nullable Place target(ServerPlayer player, Team team, Army.Standing standing) {
		MinecraftServer server = player.level().getServer();
		int ready = standing.capacity() < 16 ? 1 : standing.capacity() < 28 ? 2 : standing.capacity() < 48 ? 3 : 4;
		Territory.Place best = null;
		Territory.Place nearest = null;
		double bestDistance = Double.MAX_VALUE;
		double nearestDistance = Double.MAX_VALUE;
		List<Territory.Place> places = Territory.around(player.level(), player.getBlockX(), player.getBlockZ(), RADIUS);
		for (Territory.Place place : places) {
			Territory.Holder holder = Territory.holder(server, place);
			boolean ours = holder.taken() ? Economy.account(server, holder.team()) == team : place.side() == team;
			if (ours) {
				continue;
			}
			double distance = Math.hypot(place.post().getX() - player.getX(), place.post().getZ() - player.getZ());
			if (distance < nearestDistance) {
				nearest = place;
				nearestDistance = distance;
			}
			if (difficulty(place) <= ready && distance < bestDistance) {
				best = place;
				bestDistance = distance;
			}
		}
		return best != null ? best : nearest;
	}
}
