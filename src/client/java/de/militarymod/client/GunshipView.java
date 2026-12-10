package de.militarymod.client;

import de.militarymod.entity.AttackHelicopterEntity;
import de.militarymod.entity.GunshipEntity;
import de.militarymod.entity.ShipEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Sensor zoom of the gunship's gun and fire-control stations and of the destroyer's guns (mouse wheel). */
public final class GunshipView {
	public static final int[] LEVELS = {1, 2, 4, 8};
	public static int index = 0;

	private GunshipView() {}

	public static @Nullable GunshipEntity ship(@Nullable Player player) {
		return player != null && player.getVehicle() instanceof GunshipEntity ship ? ship : null;
	}

	public static int seat(@Nullable Player player) {
		GunshipEntity ship = ship(player);
		return ship == null ? -1 : ship.seatOf(player);
	}

	/** True while the player mans a weapon station (gunship, destroyer or the helicopter's front seat) in first person. */
	public static boolean atStation(@Nullable Player player) {
		if (player == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return false;
		}
		if (player.getVehicle() instanceof ShipEntity warship) {
			int station = warship.seatOf(player);
			return warship.type() == ShipEntity.Type.DESTROYER && (station == ShipEntity.STATION_GUN || station == ShipEntity.STATION_FLAK);
		}
		if (player.getVehicle() instanceof AttackHelicopterEntity heli) {
			return heli.seatOf(player) == AttackHelicopterEntity.SEAT_GUNNER;
		}
		return seat(player) > GunshipEntity.SEAT_PILOT;
	}

	public static int zoom() {
		return LEVELS[index];
	}

	public static void scroll(double amount) {
		if (amount > 0) {
			index = Math.min(LEVELS.length - 1, index + 1);
		} else if (amount < 0) {
			index = Math.max(0, index - 1);
		}
	}
}
