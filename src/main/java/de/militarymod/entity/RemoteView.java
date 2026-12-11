package de.militarymod.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.militarymod.MilitaryMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A pilot who flies a falcon far away would lose the world around the drone: the server only sends chunks and
 * entities that are close to the player's body. So while the falcon flies, the pilot's body follows the camera, the
 * same way vanilla does it for a spectator who looks through another entity: the chunks, the simulation and the
 * drone itself stay with the pilot, wherever the drone goes.
 *
 * <p>The body is invisible and cannot be hurt while it is away. When the flight ends, for whatever reason, it is
 * brought back to where it started and sits down in the vehicle it left (the missile truck).
 */
public final class RemoteView {
	private record Session(UUID drone, Vec3 home, float yaw, float pitch, @Nullable UUID vehicle, boolean wasInvisible) {}

	private static final class Remount {
		final UUID vehicle;
		int ticks = 80;

		Remount(UUID vehicle) {
			this.vehicle = vehicle;
		}
	}

	/**
	 * Saved with the player while the body is away: whoever quits or crashes during a flight would otherwise come back
	 * in mid-air, far from home. Joining the game brings the body home (see {@link #recover}).
	 */
	private record Recovery(double x, double y, double z, float yaw, float pitch, boolean invisible) {
		static final Codec<Recovery> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.DOUBLE.fieldOf("x").forGetter(Recovery::x),
			Codec.DOUBLE.fieldOf("y").forGetter(Recovery::y),
			Codec.DOUBLE.fieldOf("z").forGetter(Recovery::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(Recovery::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(Recovery::pitch),
			Codec.BOOL.fieldOf("invisible").forGetter(Recovery::invisible)).apply(i, Recovery::new));
	}

	private static final AttachmentType<Recovery> RECOVERY = AttachmentRegistry.createPersistent(MilitaryMod.id("remote_flight"), Recovery.CODEC);

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static final Map<UUID, Remount> REMOUNTS = new HashMap<>();

	private RemoteView() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(RemoteView::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> recover(handler.getPlayer()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
				end(p);
			}
		});
	}

	/** Is this player's body away with a drone right now? (Then it cannot be hurt.) */
	public static boolean active(Entity player) {
		return player instanceof ServerPlayer && SESSIONS.containsKey(player.getUUID());
	}

	/** Where the pilot's body started, or {@code null} when it is not away. */
	public static @Nullable Vec3 home(Entity player) {
		Session s = SESSIONS.get(player.getUUID());
		return s == null ? null : s.home;
	}

	/** The pilot's body leaves its seat and follows the drone. */
	public static void begin(ServerPlayer player, DroneEntity drone) {
		Session old = SESSIONS.get(player.getUUID());
		if (old != null) {
			end(player);
		}
		REMOUNTS.remove(player.getUUID());
		Entity vehicle = player.getVehicle();
		UUID vehicleId = vehicle != null && vehicle.isAlive() ? vehicle.getUUID() : null;
		SESSIONS.put(player.getUUID(), new Session(drone.getUUID(), player.position(), player.getYRot(), player.getXRot(), vehicleId, player.isInvisible()));
		player.setAttached(RECOVERY, new Recovery(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), player.isInvisible()));
		drone.setHome(player.blockPosition());
		if (vehicle != null) {
			player.stopRiding();
		}
		player.setInvisible(true);
		player.setCamera(drone);
	}

	/** The pilot's body comes home. Safe to call at any time, also for a player who is not away. */
	public static void end(@Nullable ServerPlayer player) {
		if (player == null) {
			return;
		}
		Session s = SESSIONS.remove(player.getUUID());
		if (s == null) {
			return;
		}
		player.setInvisible(s.wasInvisible);
		if (!player.isAlive() || player.isRemoved() || !(player.level() instanceof ServerLevel level)) {
			return;
		}
		player.removeAttached(RECOVERY);
		player.setCamera(null);
		player.teleportTo(level, s.home.x, s.home.y, s.home.z, Set.of(), s.yaw, s.pitch, true);
		player.resetFallDistance();
		if (s.vehicle != null && !sitDown(level, player, s.vehicle)) {
			// the truck's chunk may still be loading
			REMOUNTS.put(player.getUUID(), new Remount(s.vehicle));
		}
	}

	/** A player who was saved during a flight (quit, crash) is brought home when he joins again. */
	private static void recover(ServerPlayer player) {
		Recovery r = player.getAttached(RECOVERY);
		if (r == null) {
			return;
		}
		player.removeAttached(RECOVERY);
		player.setInvisible(r.invisible);
		if (player.level() instanceof ServerLevel level) {
			player.setCamera(null);
			player.teleportTo(level, r.x, r.y, r.z, Set.of(), r.yaw, r.pitch, true);
			player.resetFallDistance();
		}
	}

	/** For tests: is a recovery saved with this player? */
	public static boolean hasRecovery(ServerPlayer player) {
		return player.hasAttached(RECOVERY);
	}

	private static boolean sitDown(ServerLevel level, ServerPlayer player, UUID vehicleId) {
		Entity vehicle = level.getEntity(vehicleId);
		if (vehicle == null || !vehicle.isAlive()) {
			return false;
		}
		return player.getVehicle() == vehicle || player.startRiding(vehicle, false, false);
	}

	private static void tick(MinecraftServer server) {
		if (!SESSIONS.isEmpty()) {
			List<ServerPlayer> home = new ArrayList<>();
			for (Map.Entry<UUID, Session> e : new ArrayList<>(SESSIONS.entrySet())) {
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null) {
					SESSIONS.remove(e.getKey());
				} else if (!(p.level() instanceof ServerLevel level) || !(level.getEntity(e.getValue().drone) instanceof DroneEntity d)
					|| d.isRemoved() || !p.getUUID().equals(d.pilotId())) {
					// a safety net: whenever the drone is gone or no longer flown by this player, the body comes home
					home.add(p);
				}
			}
			home.forEach(RemoteView::end);
		}
		if (!REMOUNTS.isEmpty()) {
			Iterator<Map.Entry<UUID, Remount>> it = REMOUNTS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, Remount> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null || p.getVehicle() != null || --e.getValue().ticks < 0
					|| !(p.level() instanceof ServerLevel level) || sitDown(level, p, e.getValue().vehicle)) {
					it.remove();
				}
			}
		}
	}
}
