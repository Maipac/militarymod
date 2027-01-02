package de.militarymod.client;

import de.militarymod.block.RadarStationBlockEntity;
import de.militarymod.missile.SatelliteScanner;
import de.militarymod.network.ModNetworking;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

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
			case RadarStationBlockEntity.TYPE_TOWER -> 0xFFFF6060;
			case RadarStationBlockEntity.TYPE_OWN_TOWER -> 0xFF60FF60;
			default -> 0xFFC070FF;
		};
	}

	static Component name(ModNetworking.RadarContact c) {
		// the label is a translation key, except for players: their name has no translation and shows as it is
		Component name = Component.translatable(c.label());
		return c.type() == RadarStationBlockEntity.TYPE_OWN_TOWER ? Component.translatable("radar.militarymod.tower.own", name) : name;
	}

	/**
	 * Whether a scope writes the name next to the contact: only for real players. Everything else (soldiers, vehicles,
	 * towers) shows its name under the mouse, or a base would be buried in text.
	 */
	static boolean labelled(ModNetworking.RadarContact c) {
		return c.type() == RadarStationBlockEntity.TYPE_PLAYER && !c.label().startsWith("entity.");
	}

	static boolean isTower(int type) {
		return type == RadarStationBlockEntity.TYPE_TOWER || type == RadarStationBlockEntity.TYPE_OWN_TOWER;
	}

	/** Drawing order: towers lie over everything on the ground (a base is full of soldiers), aircraft and missiles over them. */
	static int layer(ModNetworking.RadarContact c) {
		if (isTower(c.type())) {
			return 1;
		}
		return c.type() == RadarStationBlockEntity.TYPE_MISSILE || c.type() == RadarStationBlockEntity.TYPE_ROCKET
			|| c.type() == RadarStationBlockEntity.TYPE_AIRCRAFT ? 2 : 0;
	}

	static List<ModNetworking.RadarContact> layered(List<ModNetworking.RadarContact> contacts) {
		List<ModNetworking.RadarContact> out = new ArrayList<>(contacts);
		out.sort(Comparator.comparingInt(ContactStyle::layer));
		return out;
	}

	/** Towers are hollow squares, so they stand apart from the dots of everything that moves. */
	static void towerIcon(GuiGraphicsExtractor g, int x, int y, int color) {
		g.fill(x - 3, y - 3, x + 4, y + 4, 0xFF000000);
		g.fill(x - 2, y - 2, x + 3, y + 3, color);
		g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF000000);
	}

	/**
	 * The tower marker within a few pixels of {@code (mx, my)} on a satellite picture drawn at {@code left/top} with
	 * {@code size} pixels, or null. A click next to a tower means the tower.
	 */
	static ModNetworking.@Nullable RadarContact towerAt(ModNetworking.SatelliteImagePayload img, double mx, double my, int left, int top, int size) {
		double span = SatelliteScanner.SIZE * img.scale();
		ModNetworking.RadarContact best = null;
		double bestDist = 36.0;
		for (ModNetworking.RadarContact c : img.markers()) {
			if (!isTower(c.type())) {
				continue;
			}
			double x = left + (c.dx() / span + 0.5) * size;
			double y = top + (c.dz() / span + 0.5) * size;
			double d = (mx - x) * (mx - x) + (my - y) * (my - y);
			if (d <= bestDist) {
				bestDist = d;
				best = c;
			}
		}
		return best;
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
