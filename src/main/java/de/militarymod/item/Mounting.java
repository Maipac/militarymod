package de.militarymod.item;

import de.militarymod.entity.Crewed;
import de.militarymod.entity.SoldierEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * "Mount / dismount" on the command tablet. While there are free seats and soldiers around, everybody gets in: the
 * drivers first. Once nobody else fits or nobody is left outside, the troops get out again and the drivers stay.
 */
final class Mounting {
	/** Without a unit: the vehicles this close to the commander. */
	private static final double VEHICLE_RANGE = 32.0;
	/** Members of the unit are called in from this far. */
	private static final double MEMBER_RANGE = 96.0;

	private Mounting() {}

	static void toggle(ServerLevel level, Player player, ItemStack stack) {
		List<Crewed> vehicles = vehicles(level, player, stack);
		if (vehicles.isEmpty()) {
			tell(player, ChatFormatting.RED, "message.militarymod.mount_no_vehicle");
			return;
		}
		List<SoldierEntity> waiting = waiting(level, player, stack);
		if (vehicles.stream().anyMatch(c -> !full(c)) && !waiting.isEmpty()) {
			mount(level, player, stack, vehicles, waiting);
		} else {
			dismount(level, player, stack, vehicles);
		}
	}

	private static boolean full(Crewed vehicle) {
		return vehicle.vehicle().getPassengers().size() >= vehicle.crewSeats();
	}

	/** The unit's vehicles that are around, or else every land vehicle nearby that obeys. */
	private static List<Crewed> vehicles(ServerLevel level, Player player, ItemStack stack) {
		List<Crewed> found = new ArrayList<>();
		for (UUID id : CommandTabletItem.unit(stack)) {
			if (level.getEntity(id) instanceof Crewed c && usable(c, player) && c.vehicle().distanceTo(player) <= MEMBER_RANGE) {
				found.add(c);
			}
		}
		if (found.isEmpty()) {
			AABB box = player.getBoundingBox().inflate(VEHICLE_RANGE, 12.0, VEHICLE_RANGE);
			for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m instanceof Crewed c && !c.afloat() && usable(c, player))) {
				found.add((Crewed) mob);
			}
		}
		found.sort(Comparator.comparingDouble(c -> c.vehicle().distanceToSqr(player)));
		return found;
	}

	private static boolean usable(Crewed c, Player player) {
		return c.vehicle().isAlive() && c.mayCommand(player) && c.crewObeys(player);
	}

	/** Own soldiers on foot: members of the unit first, then everybody else nearby. */
	private static List<SoldierEntity> waiting(ServerLevel level, Player player, ItemStack stack) {
		List<SoldierEntity> soldiers = new ArrayList<>();
		for (UUID id : CommandTabletItem.squadIds(stack)) {
			if (level.getEntity(id) instanceof SoldierEntity s && s.distanceTo(player) <= MEMBER_RANGE) {
				soldiers.add(s);
			}
		}
		for (SoldierEntity s : CommandTabletItem.squad(level, player)) {
			if (!soldiers.contains(s)) {
				soldiers.add(s);
			}
		}
		soldiers.removeIf(s -> !s.isAlive() || s.isPassenger() || s.isPatrol() || s.isGarrison() || !s.canCommand(player));
		return soldiers;
	}

	private static void mount(ServerLevel level, Player player, ItemStack stack, List<Crewed> vehicles, List<SoldierEntity> waiting) {
		List<SoldierEntity> boarded = new ArrayList<>();
		// a driver for everybody first
		for (Crewed c : vehicles) {
			if (c.helmsman() == null && !full(c)) {
				board(player, c, waiting, boarded);
			}
		}
		// then one after the other into each vehicle until all are full or nobody is left
		boolean more = true;
		while (more) {
			more = false;
			for (Crewed c : vehicles) {
				if (!full(c)) {
					more |= board(player, c, waiting, boarded);
				}
			}
		}
		for (Crewed c : vehicles) {
			if (c.npcDriver() != null && !CommandTabletItem.unit(stack).contains(c.vehicle().getUUID())) {
				CommandTabletItem.addToUnit(level, stack, c.vehicle().getUUID());
			}
		}
		// whoever found no seat belongs to the unit all the same
		CommandTabletItem.addToSquad(stack, boarded);
		CommandTabletItem.addToSquad(stack, waiting);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 0.8F);
		tell(player, ChatFormatting.GREEN, waiting.isEmpty() ? "message.militarymod.mounted" : "message.militarymod.mounted_left",
			boarded.size(), CommandTabletItem.unit(stack).size(), waiting.size());
	}

	/** The nearest waiting soldier takes a seat. */
	private static boolean board(Player player, Crewed vehicle, List<SoldierEntity> waiting, List<SoldierEntity> boarded) {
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
		boarded.add(soldier);
		return true;
	}

	/** Everybody but the drivers gets out and follows the commander. Ships keep their crews: they would only swim. */
	private static void dismount(ServerLevel level, Player player, ItemStack stack, List<Crewed> vehicles) {
		List<SoldierEntity> out = new ArrayList<>();
		for (Crewed c : vehicles) {
			if (c.afloat()) {
				continue;
			}
			SoldierEntity driver = c.npcDriver();
			for (Entity rider : List.copyOf(c.vehicle().getPassengers())) {
				if (rider instanceof SoldierEntity s && s != driver && !s.isPatrol() && s.canCommand(player)) {
					s.stopRiding();
					s.setOwner(player.getUUID());
					s.orderFollow();
					out.add(s);
				}
			}
		}
		if (out.isEmpty()) {
			tell(player, ChatFormatting.YELLOW, "message.militarymod.dismount_nobody");
			return;
		}
		CommandTabletItem.addToSquad(stack, out);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.NEUTRAL, 1.0F, 1.2F);
		tell(player, ChatFormatting.YELLOW, "message.militarymod.dismounted", out.size());
	}

	private static void tell(Player player, ChatFormatting color, String key, Object... args) {
		player.sendOverlayMessage(Component.translatable(key, args).withStyle(color));
	}
}
