package de.militarymod.client;

import de.militarymod.entity.TransportPlaneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Heads-up display of the transport plane: flight data for the pilot, the ramp, the cargo hold, and the green light for the jump. */
final class TransportHud {
	private static int cachedHeight = 80;
	private static int cachedAt = -100;

	private TransportHud() {}

	static void draw(GuiGraphicsExtractor g, Minecraft mc, TransportPlaneEntity plane) {
		if (mc.player == null) {
			return;
		}
		int w = g.guiWidth();
		int h = g.guiHeight();
		int seat = plane.seatOf(mc.player);
		boolean pilot = plane.getControllingPassenger() == mc.player;
		boolean airborne = !plane.onGround() && plane.speed() > 0.05 || plane.getY() > 0 && !plane.onGround();
		if (mc.player.tickCount - cachedAt >= 5) {
			cachedAt = mc.player.tickCount;
			cachedHeight = plane.heightAboveGround();
		}
		int occupied = plane.getPassengers().size();
		Component ramp = Component.translatable(plane.rampOpen() ? "hud.militarymod.transport.ramp_open" : "hud.militarymod.transport.ramp_shut");
		Component hold = Component.translatable("hud.militarymod.transport.hold", occupied, TransportPlaneEntity.SEATS, plane.cargoCount(), TransportPlaneEntity.CARGO_SLOTS, ramp);
		box(g, mc, hold, (w - mc.font.width(hold)) / 2, h - 112, plane.rampOpen() ? 0xFF70E070 : 0xFFE0C040);
		if (pilot) {
			boolean stall = plane.speed() < plane.stallSpeed() && airborne && !plane.onGround();
			Component flight = Component.translatable("hud.militarymod.transport.flight", (int) Math.round(plane.speed() * 72.0), (int) plane.getY(),
				cachedHeight >= 80 ? "80+" : String.valueOf(cachedHeight), Math.round(plane.throttle() * 100), (int) plane.getHealth(), (int) plane.getMaxHealth());
			box(g, mc, flight, (w - mc.font.width(flight)) / 2, h - 96, stall ? 0xFFFF5050 : 0xFF60E0FF);
			Component keys = Component.translatable("hud.militarymod.transport.keys_pilot", MilitaryModClient.jetWeaponKey.getTranslatedKeyMessage(),
				MilitaryModClient.flareKey.getTranslatedKeyMessage());
			box(g, mc, keys, 6, 6, 0xFF90A0B0);
			if (stall && mc.player.tickCount / 5 % 2 == 0) {
				g.centeredText(mc.font, Component.translatable("hud.militarymod.jet_stall"), w / 2, h / 2 + 20, 0xFFFF4040);
			}
		} else {
			Component where = Component.translatable("hud.militarymod.transport.seat." + (seat == TransportPlaneEntity.SEAT_COPILOT ? "copilot" : "troop"),
				(int) Math.round(plane.speed() * 72.0), (int) plane.getY(), cachedHeight >= 80 ? "80+" : String.valueOf(cachedHeight));
			box(g, mc, where, (w - mc.font.width(where)) / 2, h - 96, 0xFF60E0FF);
			Component keys = Component.translatable("hud.militarymod.transport.keys_troop");
			box(g, mc, keys, 6, 6, 0xFF90A0B0);
		}
		if (plane.rampOpen() && cachedHeight >= 12 && !plane.onGround()) {
			// the jump light
			boolean blink = mc.player.tickCount / 6 % 2 == 0;
			Component go = Component.translatable(pilot ? "hud.militarymod.transport.green_pilot" : "hud.militarymod.transport.green_go");
			int gw = mc.font.width(go);
			g.fill(w / 2 - gw / 2 - 8, 26, w / 2 + gw / 2 + 8, 44, blink ? 0xC020A020 : 0xA0108010);
			g.centeredText(mc.font, go, w / 2, 31, 0xFFFFFFFF);
		}
	}

	private static void box(GuiGraphicsExtractor g, Minecraft mc, Component text, int x, int y, int color) {
		int tw = mc.font.width(text);
		g.fill(x - 4, y - 3, x + tw + 4, y + 11, 0x90000000);
		g.text(mc.font, text, x, y, color, true);
	}
}
