package de.militarymod.item;

import de.militarymod.entity.Crewed;
import de.militarymod.entity.SoldierEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * "Mount / dismount" on the command tablet without a unit: while there are free seats and soldiers around, everybody
 * gets in, the drivers first. Once nobody else fits or nobody is left outside, the troops get out again and the drivers
 * stay. Units have posts of their own (see {@link de.militarymod.unit.Units}).
 */
final class Mounting {
	/** The vehicles this close to the commander. */
	private static final double VEHICLE_RANGE = 32.0;

	private Mounting() {}

	static void toggle(ServerLevel level, Player player) {
		AABB box = player.getBoundingBox().inflate(VEHICLE_RANGE, 12.0, VEHICLE_RANGE);
		List<Crewed> vehicles = new ArrayList<>();
		for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
				m -> m instanceof Crewed c && !c.afloat() && m.isAlive() && c.mayCommand(player) && c.crewObeys(player))) {
			vehicles.add((Crewed) mob);
		}
		if (vehicles.isEmpty()) {
			tell(player, ChatFormatting.RED, "message.militarymod.mount_no_vehicle");
			return;
		}
		vehicles.sort(Comparator.comparingDouble(c -> c.vehicle().distanceToSqr(player)));
		List<SoldierEntity> waiting = CommandTabletItem.squad(level, player);
		waiting.removeIf(s -> s.isPassenger() || s.isPatrol() || s.isGarrison());
		if (vehicles.stream().anyMatch(c -> !full(c)) && !waiting.isEmpty()) {
			mount(level, player, vehicles, waiting);
		} else {
			dismount(level, player, vehicles);
		}
	}

	private static boolean full(Crewed vehicle) {
		return vehicle.vehicle().getPassengers().size() >= vehicle.crewSeats();
	}

	private static void mount(ServerLevel level, Player player, List<Crewed> vehicles, List<SoldierEntity> waiting) {
		int boarded = 0;
		// a driver for everybody first
		for (Crewed c : vehicles) {
			if (c.helmsman() == null && !full(c) && board(player, c, waiting)) {
				boarded++;
			}
		}
		// then one after the other into each vehicle until all are full or nobody is left
		boolean more = true;
		while (more) {
			more = false;
			for (Crewed c : vehicles) {
				if (!full(c) && board(player, c, waiting)) {
					boarded++;
					more = true;
				}
			}
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 0.8F);
		tell(player, ChatFormatting.GREEN, waiting.isEmpty() ? "message.militarymod.mounted" : "message.militarymod.mounted_left",
			boarded, vehicles.size(), waiting.size());
	}

	/** The nearest waiting soldier takes a seat. */
	private static boolean board(Player player, Crewed vehicle, List<SoldierEntity> waiting) {
		Entity e = vehicle.vehicle();
		SoldierEntity soldier = waiting.stream().min(Comparator.comparingDouble(e::distanceToSqr)).orElse(null);
		if (soldier == null) {
			return false;
		}
		soldier.orderIdle();
		if (!soldier.startRiding(e, true, true)) {
			return false;
		}
		soldier.setOwner(player.getUUID());
		vehicle.crewJoined(player);
		waiting.remove(soldier);
		return true;
	}

	/** Everybody but the drivers gets out and follows the commander. */
	private static void dismount(ServerLevel level, Player player, List<Crewed> vehicles) {
		int out = 0;
		for (Crewed c : vehicles) {
			SoldierEntity driver = c.npcDriver();
			for (Entity rider : List.copyOf(c.vehicle().getPassengers())) {
				if (rider instanceof SoldierEntity s && s != driver && s.unit() == null && !s.isPatrol() && s.canCommand(player)) {
					s.stopRiding();
					s.setOwner(player.getUUID());
					s.orderFollow();
					out++;
				}
			}
		}
		if (out == 0) {
			tell(player, ChatFormatting.YELLOW, "message.militarymod.dismount_nobody");
			return;
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.2F);
		tell(player, ChatFormatting.YELLOW, "message.militarymod.dismounted", out);
	}

	private static void tell(Player player, ChatFormatting color, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args).withStyle(color));
	}
}
