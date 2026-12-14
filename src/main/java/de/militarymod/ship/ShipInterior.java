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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The way in and out of the rooms below the deck. {@code G} next to a ship you may use (or {@code Shift + G} on its
 * seat) takes you into the room of that ship, {@code G} inside takes you back to the ship.
 * <p>
 * The carrier's base has a dock for one small boat: {@code G} in a boat next to the carrier moors the boat there and
 * takes everybody in it into the base, {@code G} in the boat that lies in the dock puts it into the sea beside the
 * carrier and everybody rides off in it.
 */
public final class ShipInterior {
	/** The boat that lies in the dock of a new base. */
	private static final String STARTER_BOAT = "militarymod:speedboat";

	/** How close to the hull the player has to be to go in. */
	public static final double REACH = 8.0;

	/** Players who came out while their ship (or boat) was not there yet: they take a seat as soon as it is. */
	private record Boarding(UUID vehicle, long start, long deadline) {}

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
		boolean rebuilt = false;
		if (plot == null) {
			plot = data.allocate(ship.type().ordinal(), ship.getUUID());
			ship.setInteriorId(plot.id);
			ShipInteriorBuilder.build(interior, plot.id, ship.type());
			if (ShipInteriorBuilder.hasDock(ship.type(), plot.layout)) {
				data.setBoat(plot, STARTER_BOAT);
			}
		} else if (plot.layout < ShipInteriorBuilder.layout(ship.type()) && !occupied(server, plot)) {
			// an old room (the big hall of the carrier) becomes the new base; its chests are moved over
			ShipInteriorBuilder.rebuild(interior, plot.id, ship.type(), plot.layout);
			data.setLayout(plot, ShipInteriorBuilder.layout(ship.type()));
			if (ShipInteriorBuilder.hasDock(ship.type(), plot.layout)) {
				data.setBoat(plot, STARTER_BOAT);
			}
			rebuilt = true;
		}
		data.attach(plot, ship.getUUID());
		data.track(plot, ship.level().dimension(), ship.position(), ship.getYRot());
		BlockPos origin = ShipInteriors.origin(plot.id);
		if (player.getVehicle() instanceof AbstractBoat boat && ShipInteriorBuilder.hasDock(ship.type(), plot.layout) && dock(player, boat, data, plot, interior)) {
			player.sendOverlayMessage(Component.translatable("message.militarymod.interior_docked", ship.getName()).withStyle(ChatFormatting.GREEN));
			return;
		}
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		Vec3 in = ShipInteriorBuilder.entrance(ship.type(), plot.layout);
		player.teleportTo(interior, origin.getX() + in.x, origin.getY() + in.y, origin.getZ() + in.z, Set.of(), 0.0F, 10.0F, true);
		present(interior, plot);
		player.sendOverlayMessage(Component.translatable("message.militarymod.interior_entered", ship.getName()).withStyle(ChatFormatting.GREEN));
		if (rebuilt) {
			player.sendSystemMessage(Component.translatable("message.militarymod.interior_rebuilt").withStyle(ChatFormatting.GOLD));
		}
	}

	/**
	 * The boat is moored at the dock of the base: it becomes the boat of the plot (the one in the pool is only its
	 * picture) and everybody in it stands on the pier. Returns false (nothing happened) when it cannot be moored, the
	 * player then walks in without it.
	 */
	private static boolean dock(ServerPlayer player, AbstractBoat boat, ShipInteriors data, ShipInteriors.Plot plot, ServerLevel interior) {
		if (boat instanceof AbstractChestBoat) {
			say(player, "message.militarymod.interior_dock_chest_boat", ChatFormatting.GOLD);
			return false;
		}
		ShipInteriorBuilder.load(interior, plot.id, ShipEntity.Type.values()[plot.type], plot.layout);
		if (plot.boat() != null || ShipInteriorBuilder.dockLoaded(interior, plot.id) && !ShipInteriorBuilder.dockedBoats(interior, plot.id).isEmpty()) {
			say(player, "message.militarymod.interior_dock_full", ChatFormatting.GOLD);
			return false;
		}
		List<ServerPlayer> riders = new ArrayList<>();
		for (Entity passenger : boat.getPassengers()) {
			if (passenger instanceof ServerPlayer p) {
				riders.add(p);
			}
		}
		boat.ejectPassengers();
		data.setBoat(plot, BuiltInRegistries.ENTITY_TYPE.getKey(boat.getType()).toString());
		boat.discard();
		BlockPos origin = ShipInteriors.origin(plot.id);
		int i = 0;
		for (ServerPlayer p : riders) {
			Vec3 stand = ShipInteriorBuilder.dockStand(i++);
			p.teleportTo(interior, origin.getX() + stand.x, origin.getY() + stand.y, origin.getZ() + stand.z, Set.of(), ShipInteriorBuilder.DOCK_YAW, 10.0F, true);
			if (p != player) {
				p.sendOverlayMessage(Component.translatable("message.militarymod.interior_docked", Component.translatable("entity.militarymod.carrier_ship")).withStyle(ChatFormatting.GREEN));
			}
		}
		present(interior, plot);
		return true;
	}

	/** The entity type for a stored key (always a plain boat, see {@link #dock}), oak when the key is unknown. */
	private static EntityType<?> boatType(@Nullable String key) {
		Identifier id = key == null ? null : Identifier.tryParse(key);
		return id == null ? EntityTypes.OAK_BOAT : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(EntityTypes.OAK_BOAT);
	}

	/** Puts the picture of the moored boat into the pool, when there is none yet. */
	private static void present(ServerLevel interior, ShipInteriors.Plot plot) {
		if (plot.boat() == null || !ShipInteriorBuilder.hasDock(ShipEntity.Type.values()[plot.type], plot.layout)
			|| !ShipInteriorBuilder.dockedBoats(interior, plot.id).isEmpty()) {
			return;
		}
		if (boatType(plot.boat()).create(interior, EntitySpawnReason.TRIGGERED) instanceof AbstractBoat boat) {
			BlockPos o = ShipInteriors.origin(plot.id);
			Vec3 at = ShipInteriorBuilder.dockBoatPos();
			boat.snapTo(o.getX() + at.x, o.getY() + at.y, o.getZ() + at.z, ShipInteriorBuilder.DOCK_YAW, 0.0F);
			interior.addFreshEntity(boat);
		}
	}

	/**
	 * Keeps the pool in order while somebody is in the room (the entities of the room are loaded then): a second boat
	 * (the one that was stored while the chunk was not loaded) goes away, a boat that is gone (taken out by hand) is
	 * forgotten, a boat that somebody put into the pool becomes the moored boat.
	 */
	private static void syncDock(ServerLevel interior, ShipInteriors data, ShipInteriors.Plot plot) {
		if (!ShipInteriorBuilder.hasDock(ShipEntity.Type.values()[plot.type], plot.layout) || !ShipInteriorBuilder.dockLoaded(interior, plot.id)) {
			return;
		}
		List<AbstractBoat> boats = ShipInteriorBuilder.dockedBoats(interior, plot.id);
		if (boats.size() > 1) {
			AbstractBoat keep = boats.get(0);
			for (AbstractBoat b : boats) {
				if (!b.getPassengers().isEmpty()) {
					keep = b;
					break;
				}
			}
			for (AbstractBoat b : boats) {
				if (b != keep) {
					b.ejectPassengers();
					b.discard();
				}
			}
			boats = List.of(keep);
		}
		if (boats.isEmpty()) {
			data.setBoat(plot, null);
		} else if (plot.boat() == null && !(boats.get(0) instanceof AbstractChestBoat)) {
			data.setBoat(plot, BuiltInRegistries.ENTITY_TYPE.getKey(boats.get(0).getType()).toString());
		}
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
		if (player.getVehicle() instanceof AbstractBoat boat && ShipInteriorBuilder.hasDock(ShipEntity.Type.values()[plot.type], plot.layout)) {
			launch(player, boat, data, plot, sea);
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

	/**
	 * The boat of the dock is put into the sea beside the carrier, and everybody in it rides off in it. The carrier
	 * does not have to be loaded: its last known position is used.
	 */
	private static void launch(ServerPlayer player, AbstractBoat boat, ShipInteriors data, ShipInteriors.Plot plot, ServerLevel sea) {
		Vec3 center;
		float yaw;
		if (sea.getEntity(plot.ship()) instanceof ShipEntity ship && ship.isAlive()) {
			center = ship.position();
			yaw = ship.getYRot();
		} else if (plot.pos() != null) {
			center = plot.pos();
			yaw = plot.yaw();
		} else {
			toSpawn(player);
			return;
		}
		Vec3 spot = launchSpot(sea, center, yaw, ShipEntity.Type.values()[plot.type]);
		if (spot == null) {
			say(player, "message.militarymod.interior_dock_no_water", ChatFormatting.RED);
			return;
		}
		List<ServerPlayer> riders = new ArrayList<>();
		for (Entity passenger : boat.getPassengers()) {
			if (passenger instanceof ServerPlayer p) {
				riders.add(p);
			}
		}
		EntityType<?> type = boat.getType();
		boat.ejectPassengers();
		boat.discard();
		data.setBoat(plot, null);
		if (!(type.create(sea, EntitySpawnReason.TRIGGERED) instanceof AbstractBoat out)) {
			return;
		}
		out.snapTo(spot.x, spot.y, spot.z, yaw + 90.0F, 0.0F);
		sea.addFreshEntity(out);
		MinecraftServer server = sea.getServer();
		for (ServerPlayer p : riders) {
			p.teleportTo(sea, spot.x, spot.y + 0.6, spot.z, Set.of(), yaw + 90.0F, 0.0F, true);
			// the player is in the other level only after the teleport: they take their place in the boat on the next tick
			BOARDING.put(p.getUUID(), new Boarding(out.getUUID(), server.getTickCount() + 1L, server.getTickCount() + 200L));
			p.sendOverlayMessage(Component.translatable("message.militarymod.interior_launched").withStyle(ChatFormatting.GREEN));
		}
	}

	/** Open water beside the hull for the boat: first the port side, then starboard, from the middle towards bow and stern. */
	private static @Nullable Vec3 launchSpot(ServerLevel sea, Vec3 center, float yaw, ShipEntity.Type type) {
		double surface = center.y + ShipEntity.DRAFT;
		double[] along = {0.0, 8.0, -8.0, 16.0, -16.0};
		for (double z : along) {
			for (int side = 1; side >= -1; side -= 2) {
				double x = side * (type.beam / 2.0 + 4.0);
				Vec3 flat = new Vec3(x, 0.0, z).yRot(-yaw * Mth.DEG_TO_RAD);
				double wx = center.x + flat.x;
				double wz = center.z + flat.z;
				BlockPos feet = BlockPos.containing(wx, surface - 0.3, wz);
				sea.getChunkAt(feet);
				if (sea.getFluidState(feet).is(FluidTags.WATER) && !sea.getBlockState(feet.above()).isSolid() && !sea.getBlockState(feet.above(2)).isSolid()) {
					return new Vec3(wx, surface - 0.2, wz);
				}
			}
		}
		return null;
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

	/** The ship the player can go into: the one they sit on, or the nearest they may use within reach (also from a boat). */
	private static @Nullable ShipEntity findShip(ServerPlayer player) {
		Entity vehicle = player.getVehicle();
		if (vehicle instanceof ShipEntity seat) {
			return seat.isAlive() && seat.canEnter(player) ? seat : null;
		}
		Vec3 from = player.position();
		if (vehicle instanceof AbstractBoat boat) {
			from = boat.position();
		} else if (vehicle != null) {
			return null;
		}
		ShipEntity best = null;
		double bestDistance = REACH;
		for (ShipEntity ship : player.level().getEntitiesOfClass(ShipEntity.class, player.getBoundingBox().inflate(60.0, 30.0, 60.0))) {
			if (!ship.isAlive() || !ship.canEnter(player)) {
				continue;
			}
			double d = ship.distanceToHull(from);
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
			List<ItemStack> loot = ShipInteriorBuilder.clear(interior, id, ShipEntity.Type.values()[plot.type], plot.layout);
			if (plot.boat() != null && boatType(plot.boat()).create(sea, EntitySpawnReason.TRIGGERED) instanceof AbstractBoat moored) {
				loot.add(moored.getPickResult());
			}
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
		Set<ShipInteriors.Plot> occupied = new java.util.HashSet<>();
		for (ServerPlayer player : new ArrayList<>(interior.players())) {
			ShipInteriors.Plot at = data.plotAt(player.blockPosition());
			if (player.getY() < 0.0 || at == null) {
				toSpawn(player);
			} else {
				occupied.add(at);
			}
		}
		for (ShipInteriors.Plot plot : occupied) {
			syncDock(interior, data, plot);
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
			Entity vehicle = player.level().getEntity(entry.getValue().vehicle());
			if (vehicle instanceof ShipEntity ship && ship.isAlive()) {
				if (ship.getPassengers().size() < ship.type().seatCount() && player.startRiding(ship, true, false)) {
					player.sendOverlayMessage(Component.translatable("message.militarymod.interior_left", ship.getName()).withStyle(ChatFormatting.GREEN));
				}
				it.remove();
			} else if (vehicle instanceof AbstractBoat boat && boat.isAlive()) {
				player.startRiding(boat, true, false);
				it.remove();
			}
		}
	}
}
