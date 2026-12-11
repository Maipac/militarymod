package de.militarymod.ship;

import de.militarymod.entity.ShipEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The way in and out of the rooms below the deck. {@code G} next to a ship you may use (or {@code Shift + G} on its
 * seat) takes you into the room of that ship, {@code G} inside takes you back to the ship.
 */
public final class ShipInterior {
	/** How close to the hull the player has to be to go in. */
	public static final double REACH = 8.0;

	/** Players who came out while their ship was not loaded: they take a seat as soon as the ship is there. */
	private record Boarding(UUID ship, long start, long deadline) {}

	private static final Map<UUID, Boarding> BOARDING = new HashMap<>();

	private ShipInterior() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(ShipInterior::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BOARDING.clear());
	}

	/** Whether anybody is in the room of this plot right now. */
	public static boolean occupied(MinecraftServer server, ShipInteriors.Plot plot) {
		ServerLevel interior = ShipInteriors.level(server);
		if (interior == null) {
			return false;
		}
		ShipInteriors data = ShipInteriors.get(server);
		for (ServerPlayer p : interior.players()) {
			if (data.plotAt(p.blockPosition()) == plot) {
				return true;
			}
		}
		return false;
	}

	/** The G key: in when outside, out when inside. */
	public static void toggle(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		if (player.level().dimension().equals(ShipInteriors.DIMENSION)) {
			exit(player);
		} else {
			enter(player);
		}
	}

	private static void say(ServerPlayer player, String key, ChatFormatting color) {
		player.sendOverlayMessage(Component.translatable(key).withStyle(color));
	}

	private static void enter(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		ServerLevel interior = ShipInteriors.level(server);
		if (interior == null) {
			say(player, "message.militarymod.interior_missing", ChatFormatting.RED);
			return;
		}
		ShipEntity ship = findShip(player);
		if (ship == null) {
			say(player, "message.militarymod.interior_none", ChatFormatting.RED);
			return;
		}
		ShipInteriors data = ShipInteriors.get(server);
		ShipInteriors.Plot plot = ship.interiorId() > 0 ? data.plot(ship.interiorId()) : null;
		if (plot == null) {
			plot = data.allocate(ship.type().ordinal(), ship.getUUID());
			ship.setInteriorId(plot.id);
			ShipInteriorBuilder.build(interior, plot.id, ship.type());
		}
		data.attach(plot, ship.getUUID());
		data.track(plot, ship.level().dimension(), ship.position(), ship.getYRot());
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		BlockPos origin = ShipInteriors.origin(plot.id);
		Vec3 in = ShipInteriorBuilder.entrance(ship.type());
		player.teleportTo(interior, origin.getX() + in.x, origin.getY() + in.y, origin.getZ() + in.z, Set.of(), 0.0F, 10.0F, true);
		player.sendOverlayMessage(Component.translatable("message.militarymod.interior_entered", ship.getName()).withStyle(ChatFormatting.GREEN));
	}

	private static void exit(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		ShipInteriors data = ShipInteriors.get(server);
		ShipInteriors.Plot plot = data.plotAt(player.blockPosition());
		if (plot == null || plot.ship() == null || plot.dimension() == null) {
			toSpawn(player);
			return;
		}
		ServerLevel sea = server.getLevel(plot.dimension());
		if (sea == null) {
			toSpawn(player);
			return;
		}
		Entity found = sea.getEntity(plot.ship());
		if (found instanceof ShipEntity ship && ship.isAlive()) {
			boolean seat = ship.getPassengers().size() < ship.type().seatCount();
			Vec3 at = seat ? ship.position().add(0.0, ShipEntity.DRAFT + 1.0, 0.0) : ship.getDismountLocationForPassenger(player);
			player.teleportTo(sea, at.x, at.y, at.z, Set.of(), ship.getYRot(), 0.0F, true);
			if (seat) {
				// the player is in the other level only after the teleport: they take the seat on the next tick
				BOARDING.put(player.getUUID(), new Boarding(ship.getUUID(), server.getTickCount() + 1L, server.getTickCount() + 200L));
			}
			player.sendOverlayMessage(Component.translatable("message.militarymod.interior_left", ship.getName()).withStyle(ChatFormatting.GREEN));
			return;
		}
		// the ship is not loaded: it is where it was last seen, and loads as soon as somebody is there
		Vec3 last = plot.pos();
		if (last == null) {
			toSpawn(player);
			return;
		}
		player.teleportTo(sea, last.x, last.y + ShipEntity.DRAFT + 1.0, last.z, Set.of(), plot.yaw(), 0.0F, true);
		BOARDING.put(player.getUUID(), new Boarding(plot.ship(), server.getTickCount() + 1L, server.getTickCount() + 200L));
		player.sendOverlayMessage(Component.translatable("message.militarymod.interior_left_far").withStyle(ChatFormatting.GREEN));
	}

	/** Back to the world spawn: the room belongs to no ship any more. */
	public static void toSpawn(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		LevelData.RespawnData spawn = server.getRespawnData();
		ServerLevel level = server.getLevel(spawn.dimension());
		if (level == null) {
			level = server.overworld();
		}
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, spawn.pos());
		player.teleportTo(level, top.getX() + 0.5, top.getY() + 0.1, top.getZ() + 0.5, Set.of(), spawn.yaw(), 0.0F, true);
		player.sendOverlayMessage(Component.translatable("message.militarymod.interior_no_ship").withStyle(ChatFormatting.GOLD));
	}

	/** The ship the player can go into: the one they sit on, or the nearest they may use within reach. */
	private static @Nullable ShipEntity findShip(ServerPlayer player) {
		if (player.getVehicle() instanceof ShipEntity seat) {
			return seat.isAlive() && seat.canEnter(player) ? seat : null;
		}
		if (player.getVehicle() != null) {
			return null;
		}
		ShipEntity best = null;
		double bestDistance = REACH;
		for (ShipEntity ship : player.level().getEntitiesOfClass(ShipEntity.class, player.getBoundingBox().inflate(60.0, 30.0, 60.0))) {
			if (!ship.isAlive() || !ship.canEnter(player)) {
				continue;
			}
			double d = ship.distanceToHull(player.position());
			if (d < bestDistance) {
				bestDistance = d;
				best = ship;
			}
		}
		return best;
	}

	/**
	 * The ship is gone (sunk): everybody inside is put out into the sea, what was in the chests floats on the water,
	 * and the room is taken down.
	 */
	public static void shipLost(ShipEntity ship) {
		int id = ship.interiorId();
		if (id <= 0 || !(ship.level() instanceof ServerLevel sea)) {
			return;
		}
		ship.setInteriorId(0);
		MinecraftServer server = sea.getServer();
		ShipInteriors data = ShipInteriors.get(server);
		ShipInteriors.Plot plot = data.plot(id);
		if (plot == null) {
			return;
		}
		ServerLevel interior = ShipInteriors.level(server);
		if (interior != null) {
			for (ServerPlayer p : new ArrayList<>(interior.players())) {
				if (data.plotAt(p.blockPosition()) == plot) {
					p.teleportTo(sea, ship.getX(), ship.getY() + ShipEntity.DRAFT + 2.0, ship.getZ(), Set.of(), ship.getYRot(), 0.0F, true);
					p.sendOverlayMessage(Component.translatable("message.militarymod.interior_sunk").withStyle(ChatFormatting.RED));
				}
			}
			List<ItemStack> loot = ShipInteriorBuilder.clear(interior, id, ShipEntity.Type.values()[plot.type]);
			for (ItemStack stack : loot) {
				ship.spawnAtLocation(sea, stack, 1.0F);
			}
		}
		data.release(id);
	}

	/**
	 * Every tick, players that wait for their ship to load take their seat; once a second, whoever is in the interior
	 * dimension without a room (or fell out of it) is put back on the ground.
	 */
	private static void tick(MinecraftServer server) {
		if (!BOARDING.isEmpty()) {
			boardWaiting(server);
		}
		if (server.getTickCount() % 20 != 0) {
			return;
		}
		ServerLevel interior = ShipInteriors.level(server);
		if (interior == null || interior.players().isEmpty()) {
			return;
		}
		ShipInteriors data = ShipInteriors.get(server);
		for (ServerPlayer player : new ArrayList<>(interior.players())) {
			if (player.getY() < 0.0 || data.plotAt(player.blockPosition()) == null) {
				toSpawn(player);
			}
		}
	}

	private static void boardWaiting(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Boarding>> it = BOARDING.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Boarding> entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (server.getTickCount() < entry.getValue().start()) {
				continue;
			}
			if (player == null || server.getTickCount() > entry.getValue().deadline() || player.getVehicle() != null
				|| player.level().dimension().equals(ShipInteriors.DIMENSION)) {
				it.remove();
				continue;
			}
			if (player.level().getEntity(entry.getValue().ship()) instanceof ShipEntity ship && ship.isAlive()) {
				if (ship.getPassengers().size() < ship.type().seatCount() && player.startRiding(ship, true, false)) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.interior_left", ship.getName()).withStyle(ChatFormatting.GREEN));
				}
				it.remove();
			}
		}
	}
}
