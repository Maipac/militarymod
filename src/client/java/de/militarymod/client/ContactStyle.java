package de.militarymod.client;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.network.ModNetworking;
import net.minecraft.network.chat.Component;

/** Colours and names shared by the radar screen and the satellite image. */
final class ContactStyle {
	private ContactStyle() {}

	static int color(int type) {
		return switch (type) {
			case RadarStationBlockEntity.TYPE_MISSILE -> 0xFFFF3030;
			case RadarStationBlockEntity.TYPE_ROCKET -> 0xFFFF9020;
			case RadarStationBlockEntity.TYPE_AIRCRAFT -> 0xFF40E0FF;
			case RadarStationBlockEntity.TYPE_VEHICLE -> 0xFFFFE040;
			case RadarStationBlockEntity.TYPE_PLAYER -> 0xFF50FF50;
			case RadarStationBlockEntity.TYPE_SHIP -> 0xFF4C8CFF;
			default -> 0xFFC070FF;
		};
	}

	static Component name(ModNetworking.RadarContact c) {
		return c.type() == RadarStationBlockEntity.TYPE_PLAYER ? Component.literal(c.label()) : Component.translatable(c.label());
	}

	static Component typeName(int type) {
		return Component.translatable("screen.militarymod.radar.type." + type);
	}

	static String compass(double dx, double dz) {
		String[] dirs = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};
		double angle = Math.toDegrees(Math.atan2(dx, -dz));
		int i = (int) Math.round(((angle % 360) + 360) % 360 / 45.0) % 8;
		return dirs[i];
	}
}
